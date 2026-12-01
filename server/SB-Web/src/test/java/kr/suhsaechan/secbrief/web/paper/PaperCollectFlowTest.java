package kr.suhsaechan.secbrief.web.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.PaperSourceItemRepository;
import kr.suhsaechan.secbrief.advisory.paper.collector.CollectedPaper;
import kr.suhsaechan.secbrief.advisory.paper.collector.KciArticleCollector;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperCollectOutcome;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperCollector;
import kr.suhsaechan.secbrief.advisory.repository.CollectRunRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.collect.CollectRunRecorder;
import kr.suhsaechan.secbrief.application.collect.CollectRunResult;
import kr.suhsaechan.secbrief.application.paper.PaperCollectService;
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
 * 논문 수집 흐름 (DB, arXiv 수집기는 가짜): 수집 > 정규화 > 저장 > collect_run 항목 수, 실패는 실패 기록,
 * KCI 키가 없으면 수집 기록 없이 건너뜀 (관리자 화면 "키 필요"), 출처 초록 범위 밖 초록은 버림
 */
@SpringBootTest
@ActiveProfiles("test")
class PaperCollectFlowTest extends PostgresContainerTestSupport {

    @Autowired
    private KciArticleCollector kciArticleCollector;
    @Autowired
    private CollectRunRepository collectRunRepository;
    @Autowired
    private CollectRunRecorder collectRunRecorder;
    @Autowired
    private PaperSourceItemRepository paperSourceItemRepository;
    @Autowired
    private Clock clock;
    @Autowired
    private PaperSaveService paperSaveService;
    @Autowired
    private PaperRepository paperRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    // 가짜 arXiv 수집기 + 실제 KCI 수집기로 만든 수집 서비스 (빈 목록을 바꾸지 않게 직접 조립)
    private final PaperCollector arxivRssCollector = mock(PaperCollector.class);
    private final PaperCollector crossrefCollector = mock(PaperCollector.class);
    private PaperCollectService paperCollectService;
    private Source arxivSource;

    @BeforeEach
    void clear() {
        new PaperTestPapers(paperSaveService, paperRepository, sourceRepository, jdbcTemplate).clear();
        arxivSource = sourceRepository.findByCode("ARXIV_CS_CR").orElseThrow();
        jdbcTemplate.update("delete from collect_run where source_id in (select id from source where kind = 'PAPER')");
        given(arxivRssCollector.supportedFeedFormat()).willReturn(FeedFormat.ARXIV_RSS);
        given(arxivRssCollector.findMissingSetting()).willReturn(Optional.empty());
        given(crossrefCollector.supportedFeedFormat()).willReturn(FeedFormat.CROSSREF_API);
        given(crossrefCollector.findMissingSetting()).willReturn(Optional.empty());
        paperCollectService = new PaperCollectService(List.of(arxivRssCollector, crossrefCollector, kciArticleCollector),
                sourceRepository,
                collectRunRepository, collectRunRecorder, paperSaveService, paperSourceItemRepository, clock);
    }

    @Test
    void savesCollectedPapersAndRecordsCounts() {
        CollectedPaper validPaper = PaperTestPapers.arxivPaper("2611.30001", "Invented Collector Paper", Instant.now());
        CollectedPaper linklessPaper = new CollectedPaper("2611.30002", null, "No Link Paper", List.of(), "arXiv 프리프린트",
                null, "", null, null, true, true, List.of());
        given(arxivRssCollector.collect(any())).willReturn(PaperCollectOutcome.ofPapers(List.of(validPaper, linklessPaper)));

        Optional<CollectRunResult> collectRunResult = paperCollectService.collectSource(arxivSource);

        Map<String, Object> collectRun = jdbcTemplate.queryForMap(
                "select status, new_count, fetched_count, rejected_count from collect_run where source_id = ?", arxivSource.getId());
        assertThat(collectRunResult).map(CollectRunResult::status).contains(CollectStatus.SUCCESS);
        assertThat(collectRun).containsEntry("status", "SUCCESS").containsEntry("new_count", 1)
                .containsEntry("fetched_count", 2).containsEntry("rejected_count", 1);
        assertThat(paperRepository.count()).isEqualTo(1);
    }

    @Test
    void recordsFailureWithErrorCode() {
        given(arxivRssCollector.collect(any())).willThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=503"));

        Optional<CollectRunResult> collectRunResult = paperCollectService.collectSource(arxivSource);

        Map<String, Object> collectRun = jdbcTemplate.queryForMap(
                "select status, error_code, http_status from collect_run where source_id = ?", arxivSource.getId());
        assertThat(collectRunResult).map(CollectRunResult::status).contains(CollectStatus.FAILED);
        assertThat(collectRun).containsEntry("status", "FAILED").containsEntry("error_code", "EXTERNAL_API_ERROR")
                .containsEntry("http_status", 503);
    }

    @Test
    void skipsKciWithoutKeyAndLeavesNoCollectRun() {
        Source kciSource = sourceRepository.findByCode("KCI_PAPERS").orElseThrow();

        Optional<CollectRunResult> collectRunResult = paperCollectService.collectSource(kciSource);

        Integer collectRunCount = jdbcTemplate.queryForObject("select count(*) from collect_run where source_id = ?",
                Integer.class, kciSource.getId());
        assertThat(collectRunResult).isEmpty();
        assertThat(collectRunCount).isZero();
        assertThat(paperCollectService.findMissingSetting(kciSource)).contains("KCI 키가 필요해요");
    }

    @Test
    void keepsOnlyCreativeCommonsAbstractsForCrossrefJournals() {
        Source journalSource = sourceRepository.findByCode("CROSSREF_SECURITY_JOURNALS").orElseThrow();
        given(crossrefCollector.collect(any())).willReturn(PaperCollectOutcome.ofPapers(List.of(
                journalPaper("10.9999/open.1", "https://creativecommons.org/licenses/by/4.0/"),
                journalPaper("10.9999/closed.1", "https://example.org/publisher-license"),
                // 비영리·변경 금지 CC 는 초록 버림 (#217)
                journalPaper("10.9999/noncommercial.1", "http://creativecommons.org/licenses/by-nc/4.0/"),
                journalPaper("10.9999/noderivatives.1", "http://creativecommons.org/licenses/by-nc-nd/4.0/"))));

        paperCollectService.collectSource(journalSource);

        List<String> doisWithAbstract = jdbcTemplate.queryForList(
                "select doi from paper where abstract_text is not null", String.class);
        assertThat(paperRepository.count()).isEqualTo(4);
        assertThat(doisWithAbstract).containsExactly("10.9999/open.1");
    }

    @Test
    void dropsAbstractsForTitleLinkOnlySource() {
        // 관리자가 제목·링크만으로 되돌린 출처 (끝나면 시드 값 요약으로 되돌림)
        jdbcTemplate.update("update source set paper_abstract_use = 'TITLE_LINK_ONLY' where code = 'ACM_CCS'");
        try {
            Source conferenceSource = sourceRepository.findByCode("ACM_CCS").orElseThrow();
            given(crossrefCollector.collect(any())).willReturn(PaperCollectOutcome.ofPapers(List.of(
                    journalPaper("10.9999/conference.1", "https://creativecommons.org/licenses/by/4.0/"))));

            paperCollectService.collectSource(conferenceSource);

            assertThat(jdbcTemplate.queryForObject(
                    "select count(*) from paper where abstract_text is null and summary_status = 'NO_ABSTRACT'",
                    Integer.class)).isEqualTo(1);
        } finally {
            jdbcTemplate.update("update source set paper_abstract_use = 'SUMMARIZE' where code = 'ACM_CCS'");
        }
    }

    // #221: 4대 학회는 라이선스와 관계없이 초록 요약 (비영리·변경 금지 CC 도 유지), 요약 뒤 지우는 초록
    @Test
    void keepsAbstractsForSummarizeConferenceSource() {
        Source conferenceSource = sourceRepository.findByCode("ACM_CCS").orElseThrow();
        given(crossrefCollector.collect(any())).willReturn(PaperCollectOutcome.ofPapers(List.of(
                journalPaper("10.9999/conference.2", "http://creativecommons.org/licenses/by-nc-nd/4.0/"))));

        paperCollectService.collectSource(conferenceSource);

        assertThat(jdbcTemplate.queryForObject("select count(*) from paper where abstract_text is not null "
                + "and summary_status = 'PENDING' and is_abstract_retained = false", Integer.class)).isEqualTo(1);
    }

    // 시험용 Crossref 논문 (초록은 지어낸 문장, 최소 길이 80자를 넘김)
    private static CollectedPaper journalPaper(String doi, String licenseUrl) {
        return new CollectedPaper(doi, doi, "Invented Journal Paper " + doi, List.of("Kim Test"), "Invented Journal",
                Instant.parse("2026-11-20T00:00:00Z"), "https://doi.org/" + doi, licenseUrl,
                "가상의 보안 기법을 다룬 시험용 초록이에요. 실제 논문과 관계없는 문장을 길게 이어 붙여 최소 길이를 넘겨요. "
                        + "요약 입력으로 쓸 수 있는지만 확인하는 문장이라 내용은 뜻이 없어요. 숫자는 넣지 않아요.",
                false, false, List.of());
    }
}
