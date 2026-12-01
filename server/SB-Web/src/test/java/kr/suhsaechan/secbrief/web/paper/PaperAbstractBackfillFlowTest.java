package kr.suhsaechan.secbrief.web.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveOutcome;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.collector.CollectedPaper;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperAbstractFetcher;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.paper.PaperAbstractBackfillService;
import kr.suhsaechan.secbrief.application.paper.PaperAbstractBackfillState;
import kr.suhsaechan.secbrief.application.paper.PaperAbstractBackfillStatus;
import kr.suhsaechan.secbrief.application.paper.PaperAbstractFetchRecorder;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 학회 논문 초록 채우기 (#221, DB, 초록 받기 구현은 가짜):
 * 다시 받을 수 있는 출처(요약 허용 + 받기 구현)만 > 채우면 요약 대기·보관 안 함, 못 찾으면 30일 동안 다시 안 부름,
 * 요약 대기 상한·연속 실패 중단, 같은 출처 다시 수집에 초록이 오면 초록 없음 행만 채움
 * 오늘 처리 수는 DB 시도 시각으로 세어 서버를 다시 띄워도 하루 상한 유지 (#225)
 */
@SpringBootTest
@ActiveProfiles("test")
class PaperAbstractBackfillFlowTest extends PostgresContainerTestSupport {

    // 지어낸 학회 초록 (80자 이상)
    private static final String INVENTED_CONFERENCE_ABSTRACT = "We present an imaginary attack on a fictional conference "
            + "badge printer and show that a pretend firmware update closes the invented hole in our toy lab.";

    @Autowired
    private PaperSaveService paperSaveService;
    @Autowired
    private PaperRepository paperRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private PaperAbstractFetchRecorder paperAbstractFetchRecorder;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private Clock clock;

    private final PaperAbstractFetcher ndssFetcher = mock(PaperAbstractFetcher.class);
    private final PaperAbstractFetcher ieeeSpFetcher = mock(PaperAbstractFetcher.class);
    private final PaperAbstractFetcher crossrefFetcher = mock(PaperAbstractFetcher.class);
    private PaperTestPapers paperTestPapers;

    @BeforeEach
    void setUp() {
        paperTestPapers = new PaperTestPapers(paperSaveService, paperRepository, sourceRepository, jdbcTemplate);
        paperTestPapers.clear();
        given(ndssFetcher.supportedFeedFormat()).willReturn(FeedFormat.NDSS_ACCEPTED);
        given(ieeeSpFetcher.supportedFeedFormat()).willReturn(FeedFormat.IEEE_SP_ACCEPTED);
        given(crossrefFetcher.supportedFeedFormat()).willReturn(FeedFormat.CROSSREF_API);
    }

    @Test
    void fillsOnlyRefetchableSourcesAndSkipsNotFoundForRetryInterval() {
        Instant now = Instant.now();
        paperTestPapers.save("NDSS", conferencePaper("ndss-invented-one", "Invented NDSS Paper", null), now);
        paperTestPapers.save("IEEE_SP", conferencePaper("ieee-invented-one", "Invented IEEE Paper", null), now);
        // Crossref 학술지는 건별 라이선스 출처라 다시 받지 않음 (#217 판정 유지)
        paperTestPapers.save("CROSSREF_SECURITY_JOURNALS",
                PaperTestPapers.crossrefPaper("10.9999/journal.invented", "Invented Journal Paper", now, null), now);
        given(ndssFetcher.fetchAbstractText(any())).willReturn(Optional.of(INVENTED_CONFERENCE_ABSTRACT));
        given(ieeeSpFetcher.fetchAbstractText(any())).willReturn(Optional.empty());
        PaperAbstractBackfillService backfillService = createBackfillService(30);

        int filledCount = backfillService.backfillMissingAbstracts();

        assertThat(filledCount).isEqualTo(1);
        Map<String, Object> ndssPaper = readPaper("ndss-invented-one");
        assertThat(ndssPaper).containsEntry("summary_status", "PENDING").containsEntry("is_abstract_retained", false)
                .containsEntry("abstract_text", INVENTED_CONFERENCE_ABSTRACT);
        assertThat(ndssPaper.get("abstract_hash")).isNotNull();
        assertThat(ndssPaper.get("abstract_fetch_attempted_at")).isNotNull();
        Map<String, Object> ieeePaper = readPaper("ieee-invented-one");
        assertThat(ieeePaper).containsEntry("summary_status", "NO_ABSTRACT");
        assertThat(ieeePaper.get("abstract_fetch_attempted_at")).isNotNull();
        assertThat(readPaper("10.9999/journal.invented").get("abstract_fetch_attempted_at")).isNull();
        verify(crossrefFetcher, never()).fetchAbstractText(any());

        // 다음 틱: 못 찾은 IEEE 논문은 30일 동안 다시 부르지 않음
        backfillService.backfillMissingAbstracts();
        verify(ieeeSpFetcher, times(1)).fetchAbstractText(any());
        verify(ndssFetcher, times(1)).fetchAbstractText(argThat(target -> target.title().equals("Invented NDSS Paper")
                && target.landingUrl().equals("https://www.ndss-symposium.org/ndss-paper/ndss-invented-one/")));
    }

    @Test
    void skipsWhenPendingSummariesReachCeiling() {
        Instant now = Instant.now();
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2612.00001", "Invented Pending Paper", now), now);
        paperTestPapers.save("NDSS", conferencePaper("ndss-invented-two", "Invented Waiting Paper", null), now);

        int filledCount = createBackfillService(1).backfillMissingAbstracts();

        assertThat(filledCount).isZero();
        verify(ndssFetcher, never()).fetchAbstractText(any());
        assertThat(readPaper("ndss-invented-two").get("abstract_fetch_attempted_at")).isNull();
    }

    @Test
    void stopsTickAfterConsecutiveFailuresAndRecordsAttempts() {
        Instant now = Instant.now();
        for (int index = 1; index <= 4; index++) {
            paperTestPapers.save("NDSS", conferencePaper("ndss-failing-" + index, "Invented Failing Paper " + index, null), now);
        }
        given(ndssFetcher.fetchAbstractText(any())).willThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=503"));

        int filledCount = createBackfillService(30).backfillMissingAbstracts();

        assertThat(filledCount).isZero();
        verify(ndssFetcher, times(3)).fetchAbstractText(any());
        Integer attemptedCount = jdbcTemplate.queryForObject(
                "select count(*) from paper where abstract_fetch_attempted_at is not null", Integer.class);
        assertThat(attemptedCount).isEqualTo(3);
    }

    @Test
    void dailyLimitSurvivesRestartBecauseTodayCountComesFromDatabase() {
        Instant now = Instant.now();
        for (int index = 1; index <= 3; index++) {
            paperTestPapers.save("NDSS", conferencePaper("ndss-daily-" + index, "Invented Daily Paper " + index, null), now);
        }
        given(ndssFetcher.fetchAbstractText(any())).willReturn(Optional.empty());

        assertThat(createBackfillService(10, 2, 30).backfillMissingAbstracts()).isZero();
        verify(ndssFetcher, times(2)).fetchAbstractText(any());

        // 서버 재시작 = 새 서비스 > 오늘 시도 2건을 DB 에서 다시 세어 쉼
        PaperAbstractBackfillService restartedService = createBackfillService(10, 2, 30);
        restartedService.backfillMissingAbstracts();
        verify(ndssFetcher, times(2)).fetchAbstractText(any());
        PaperAbstractBackfillStatus status = restartedService.loadStatus();
        assertThat(status.state()).isEqualTo(PaperAbstractBackfillState.DAILY_LIMIT_REACHED);
        assertThat(status.todayFetchCount()).isEqualTo(2);
        assertThat(status.remainingTargetCount()).isEqualTo(1);
    }

    @Test
    void refetchFillsAbstractOfSummarizedPaperWithoutChangingStatus() {
        Instant now = Instant.now();
        paperTestPapers.save("NDSS", conferencePaper("ndss-done-one", "Invented Done Paper", null), now);
        jdbcTemplate.update("update paper set summary_status = 'DONE' where external_id = 'ndss-done-one'");
        given(ndssFetcher.fetchAbstractText(any())).willReturn(Optional.of(INVENTED_CONFERENCE_ABSTRACT));
        Paper donePaper = paperRepository.findAllWithSourceByIdIn(List.of(paperIdOf("ndss-done-one"))).getFirst();

        boolean isRefetched = createBackfillService(30).refetchAbstract(donePaper);

        // 관리자 다시 요약이 이어서 대기로 바꿈
        assertThat(isRefetched).isTrue();
        assertThat(readPaper("ndss-done-one")).containsEntry("summary_status", "DONE")
                .containsEntry("abstract_text", INVENTED_CONFERENCE_ABSTRACT);
    }

    @Test
    void sameSourceRecollectFillsAbstractOnlyForNoAbstractPaper() {
        Instant now = Instant.now();
        CollectedPaper titleOnly = conferencePaper("usenixsecurity26/invented-talk", "Invented USENIX Talk", null);
        CollectedPaper withAbstract = conferencePaper("usenixsecurity26/invented-talk", "Invented USENIX Talk",
                INVENTED_CONFERENCE_ABSTRACT);

        assertThat(paperTestPapers.save("USENIX_SECURITY", titleOnly, now)).isEqualTo(PaperSaveOutcome.CREATED);
        assertThat(paperTestPapers.save("USENIX_SECURITY", titleOnly, now)).isEqualTo(PaperSaveOutcome.DUPLICATE);
        assertThat(paperTestPapers.save("USENIX_SECURITY", withAbstract, now)).isEqualTo(PaperSaveOutcome.MERGED);
        assertThat(readPaper("usenixsecurity26/invented-talk")).containsEntry("summary_status", "PENDING")
                .containsEntry("is_abstract_retained", false);

        // 요약이 끝나 초록을 지운 뒤에는 다시 채우지 않음
        jdbcTemplate.update("update paper set summary_status = 'DONE', abstract_text = null "
                + "where external_id = 'usenixsecurity26/invented-talk'");
        assertThat(paperTestPapers.save("USENIX_SECURITY", withAbstract, now)).isEqualTo(PaperSaveOutcome.DUPLICATE);
        assertThat(readPaper("usenixsecurity26/invented-talk").get("abstract_text")).isNull();
    }

    // 한 틱 10건, 하루 300건
    private PaperAbstractBackfillService createBackfillService(int pendingCeiling) {
        return createBackfillService(10, 300, pendingCeiling);
    }

    // 관리자 설정 3개는 가짜, 요청 간격 0 (테스트는 기다리지 않음), 틱 시간 상한 5분
    private PaperAbstractBackfillService createBackfillService(int batchSize, int dailyLimit, int pendingCeiling) {
        SystemConfigService systemConfigService = mock(SystemConfigService.class);
        given(systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_BATCH_SIZE)).willReturn(batchSize);
        given(systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_DAILY_LIMIT)).willReturn(dailyLimit);
        given(systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_PENDING_CEILING)).willReturn(pendingCeiling);
        return new PaperAbstractBackfillService(List.of(ndssFetcher, ieeeSpFetcher, crossrefFetcher), sourceRepository,
                paperRepository, paperAbstractFetchRecorder, systemConfigService, clock, 300, 0);
    }

    // 학회 논문 (게시일 없음, 초록 보관 안 함), 출판처 링크는 NDSS 모양
    private static CollectedPaper conferencePaper(String externalId, String title, String abstractText) {
        return new CollectedPaper(externalId, null, title, List.of("Choi Invented"), "Invented Conference 2026", null,
                "https://www.ndss-symposium.org/ndss-paper/" + externalId.replace('/', '-') + "/", null, abstractText,
                false, false, List.of());
    }

    private long paperIdOf(String externalId) {
        return jdbcTemplate.queryForObject("select id from paper where external_id = ?", Long.class, externalId);
    }

    private Map<String, Object> readPaper(String externalId) {
        return jdbcTemplate.queryForMap("select summary_status, abstract_text, abstract_hash, is_abstract_retained, "
                + "abstract_fetch_attempted_at from paper where external_id = ?", externalId);
    }
}
