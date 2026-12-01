package kr.suhsaechan.secbrief.application.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import kr.suhsaechan.secbrief.advisory.collector.RequestIntervalThrottle;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperAbstractFetcher;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.support.MutableClock;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.data.domain.Limit;

/**
 * 초록 다시 받기 틱 (#225, DB 없음): 관리자 설정 3개로 판정 > 오늘 처리 수는 DB 시도 수 > 틱 시간 상한·요약 대기 상한까지 채우면 멈춤
 * 쉬는 이유 info 로그는 상태가 바뀔 때만
 */
@ExtendWith(OutputCaptureExtension.class)
class PaperAbstractBackfillServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
    private static final long NDSS_SOURCE_ID = 7L;
    // 지어낸 학회 초록 (정리는 기록기가 함, 여기서는 그대로 넘김)
    private static final String INVENTED_ABSTRACT = "An imaginary abstract about a pretend badge printer used only in tests.";

    private final MutableClock clock = new MutableClock(NOW);
    private final SourceRepository sourceRepository = mock(SourceRepository.class);
    private final PaperRepository paperRepository = mock(PaperRepository.class);
    private final PaperAbstractFetchRecorder paperAbstractFetchRecorder = mock(PaperAbstractFetchRecorder.class);
    private final SystemConfigService systemConfigService = mock(SystemConfigService.class);
    private final PaperAbstractFetcher ndssFetcher = mock(PaperAbstractFetcher.class);
    private final Source ndssSource = mock(Source.class);

    @BeforeEach
    void setUp() {
        given(ndssSource.getId()).willReturn(NDSS_SOURCE_ID);
        given(ndssSource.getCode()).willReturn("NDSS");
        given(ndssSource.isPaperSource()).willReturn(true);
        given(ndssSource.toPaperAbstractUse()).willReturn(PaperAbstractUse.SUMMARIZE);
        given(ndssSource.getFeedFormat()).willReturn(FeedFormat.NDSS_ACCEPTED);
        given(sourceRepository.findAllByIsEnabledTrueOrderByIdAsc()).willReturn(List.of(ndssSource));
        given(ndssFetcher.supportedFeedFormat()).willReturn(FeedFormat.NDSS_ACCEPTED);
        given(ndssFetcher.fetchAbstractText(any())).willReturn(Optional.of(INVENTED_ABSTRACT));
        given(paperAbstractFetchRecorder.recordFetchedAbstract(anyLong(), anyString())).willReturn(true);
        givenSettings(10, 300, 30);
        givenCounts(0, 0, 100);
    }

    @Test
    void readsBatchSizeAndDailyLimitFromAdminSettingsAndCountsTodayFromDatabase() {
        givenSettings(50, 300, 1000);
        // 재시작 전 오늘 이미 280건 시도 (DB 시도 시각) > 남은 20건만 읽음
        givenCounts(280, 0, 100);
        givenTargets(20);

        int filledCount = createService(Duration.ofMinutes(5)).backfillMissingAbstracts();

        assertThat(filledCount).isEqualTo(20);
        verify(paperRepository).countByAbstractFetchAttemptedAtGreaterThanEqual(SeoulCalendar.startOfToday(NOW));
        verify(paperRepository).findAbstractFetchTargets(any(), any(), eq(Limit.of(20)));
    }

    @Test
    void skipsTickWhenDailyLimitReachedOrPendingSummariesAtCeiling() {
        givenCounts(300, 0, 100);
        PaperAbstractBackfillService service = createService(Duration.ofMinutes(5));

        assertThat(service.backfillMissingAbstracts()).isZero();
        assertThat(service.loadStatus().state()).isEqualTo(PaperAbstractBackfillState.DAILY_LIMIT_REACHED);

        givenCounts(10, 30, 100);
        assertThat(service.backfillMissingAbstracts()).isZero();
        assertThat(service.loadStatus().state()).isEqualTo(PaperAbstractBackfillState.WAITING_FOR_SUMMARY);
        verify(ndssFetcher, never()).fetchAbstractText(any());
        verify(paperRepository, never()).findAbstractFetchTargets(any(), any(), any());
    }

    @Test
    void stopsStartingPapersAfterTickBudget() {
        givenSettings(100, 1000, 1000);
        givenTargets(100);

        // 요청 간격 2초, 틱 시간 상한 10초 > 0·2·4·6·8·10초 시작 6건, 12초째 멈춤
        int filledCount = createService(Duration.ofSeconds(10)).backfillMissingAbstracts();

        assertThat(filledCount).isEqualTo(6);
        verify(ndssFetcher, times(6)).fetchAbstractText(any());
    }

    @Test
    void stopsWhenFilledPapersReachPendingCeiling() {
        givenSettings(100, 1000, 30);
        // 요약 대기 25건 > 상한 30까지 5건만 채움 (학회 초록을 요약 전까지 오래 들고 있지 않게)
        givenCounts(0, 25, 100);
        givenTargets(100);

        int filledCount = createService(Duration.ofMinutes(5)).backfillMissingAbstracts();

        assertThat(filledCount).isEqualTo(5);
        verify(ndssFetcher, times(5)).fetchAbstractText(any());
    }

    @Test
    void logsPauseReasonOnlyWhenStateChanges(CapturedOutput output) {
        PaperAbstractBackfillService service = createService(Duration.ofMinutes(5));
        givenCounts(0, 30, 100);

        service.backfillMissingAbstracts();
        service.backfillMissingAbstracts();
        service.backfillMissingAbstracts();
        givenCounts(300, 0, 100);
        service.backfillMissingAbstracts();

        assertThat(countOccurrences(output.getOut(), "state changed : none -> WAITING_FOR_SUMMARY, today=0/300, pending=30/30"))
                .isEqualTo(1);
        assertThat(countOccurrences(output.getOut(), "state changed : WAITING_FOR_SUMMARY -> DAILY_LIMIT_REACHED"))
                .isEqualTo(1);
    }

    @Test
    void statusIsDisabledWhenDailyLimitZeroAndNoTargetWhenNothingLeft() {
        PaperAbstractBackfillService service = createService(Duration.ofMinutes(5));
        givenSettings(10, 0, 30);
        assertThat(service.loadStatus().state()).isEqualTo(PaperAbstractBackfillState.DISABLED);

        givenSettings(10, 300, 30);
        givenCounts(5, 0, 0);
        PaperAbstractBackfillStatus status = service.loadStatus();
        assertThat(status.state()).isEqualTo(PaperAbstractBackfillState.NO_TARGET);
        assertThat(status.remainingDailyFetchCount()).isEqualTo(295);
    }

    private PaperAbstractBackfillService createService(Duration tickBudget) {
        // 기다리지 않고 시계만 옮기는 요청 간격 2초
        RequestIntervalThrottle requestThrottle = new RequestIntervalThrottle(Duration.ofSeconds(2), clock, clock::advance);
        return new PaperAbstractBackfillService(List.of(ndssFetcher), sourceRepository, paperRepository,
                paperAbstractFetchRecorder, systemConfigService, clock, tickBudget, requestThrottle);
    }

    private void givenSettings(int batchSize, int dailyLimit, int pendingCeiling) {
        given(systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_BATCH_SIZE)).willReturn(batchSize);
        given(systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_DAILY_LIMIT)).willReturn(dailyLimit);
        given(systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_PENDING_CEILING)).willReturn(pendingCeiling);
    }

    private void givenCounts(long todayFetchCount, long pendingSummaryCount, long remainingTargetCount) {
        given(paperRepository.countByAbstractFetchAttemptedAtGreaterThanEqual(any())).willReturn(todayFetchCount);
        given(paperRepository.countBySummaryStatus(PaperSummaryStatus.PENDING)).willReturn(pendingSummaryCount);
        given(paperRepository.countAbstractFetchTargets(any(), any())).willReturn(remainingTargetCount);
    }

    private void givenTargets(int count) {
        List<Paper> papers = IntStream.rangeClosed(1, count).mapToObj(this::createPaper).toList();
        given(paperRepository.findAbstractFetchTargets(any(), any(), any())).willAnswer(invocation -> {
            Limit limit = invocation.getArgument(2);
            return papers.subList(0, Math.min(limit.max(), papers.size()));
        });
    }

    private Paper createPaper(long paperId) {
        Paper paper = mock(Paper.class);
        given(paper.getId()).willReturn(paperId);
        given(paper.getTitle()).willReturn("Invented Paper " + paperId);
        given(paper.getLandingUrl()).willReturn("https://www.ndss-symposium.org/ndss-paper/invented-" + paperId + "/");
        given(paper.getSource()).willReturn(ndssSource);
        return paper;
    }

    private static int countOccurrences(String text, String fragment) {
        return text.split(Pattern.quote(fragment), -1).length - 1;
    }
}
