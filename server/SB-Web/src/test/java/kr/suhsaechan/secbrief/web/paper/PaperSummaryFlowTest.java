package kr.suhsaechan.secbrief.web.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveOutcome;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummarizer;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummaryDraft;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummaryOutcome;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTitleClassifier;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTitleClassifier.PaperTitleClassification;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.paper.PaperSummaryProcessService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 논문 저장·요약 흐름 (DB, AI 는 가짜): 같은 출처 중복, 다른 출처의 같은 논문 합치기(출판본 링크·초록 채우기),
 * 요약 성공(CC0 초록만 보관), 초록에 없는 수치 3회 > FAILED + 검토 큐, 초록 없는 논문 제목 분류
 */
@SpringBootTest
@ActiveProfiles("test")
class PaperSummaryFlowTest extends PostgresContainerTestSupport {

    private static final Instant PUBLISHED_AT = Instant.parse("2026-11-20T00:00:00Z");

    @Autowired
    private PaperSaveService paperSaveService;
    @Autowired
    private PaperRepository paperRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PaperSummaryProcessService paperSummaryProcessService;
    @MockitoBean
    private PaperSummarizer paperSummarizer;
    @MockitoBean
    private PaperTitleClassifier paperTitleClassifier;

    private PaperTestPapers paperTestPapers;

    @BeforeEach
    void clearPapers() {
        paperTestPapers = new PaperTestPapers(paperSaveService, paperRepository, sourceRepository, jdbcTemplate);
        paperTestPapers.clear();
        given(paperSummarizer.isAvailable()).willReturn(true);
        given(paperSummarizer.getProviderCode()).willReturn("test");
        given(paperTitleClassifier.classify(any(), any())).willReturn(Map.of());
    }

    @Test
    void countsSameSourceItemAsDuplicateAndMergesPublishedVersion() {
        Instant collectedAt = Instant.now();
        PaperSaveOutcome firstOutcome = paperTestPapers.save("ARXIV_CS_CR",
                PaperTestPapers.arxivPaper("2611.00001", "An Invented Broker Defense", PUBLISHED_AT), collectedAt);
        PaperSaveOutcome repeatedOutcome = paperTestPapers.save("ARXIV_CS_CR",
                PaperTestPapers.arxivPaper("2611.00001", "An Invented Broker Defense", PUBLISHED_AT), collectedAt);
        // 같은 제목(대소문자·문장부호만 다름)의 학술지 출판본
        PaperSaveOutcome journalOutcome = paperTestPapers.save("CROSSREF_SECURITY_JOURNALS",
                PaperTestPapers.crossrefPaper("10.9999/invented.1", "An invented broker defense!", PUBLISHED_AT, null),
                collectedAt);

        Paper preprint = paperTestPapers.findByLandingUrl("https://arxiv.org/abs/2611.00001");
        assertThat(firstOutcome).isEqualTo(PaperSaveOutcome.CREATED);
        assertThat(repeatedOutcome).isEqualTo(PaperSaveOutcome.DUPLICATE);
        assertThat(journalOutcome).isEqualTo(PaperSaveOutcome.MERGED);
        assertThat(paperRepository.count()).isEqualTo(1);
        assertThat(preprint.getPublishedVersionUrl()).isEqualTo("https://doi.org/10.9999/invented.1");
        assertThat(preprint.getDoi()).isEqualTo("10.9999/invented.1");
        // 합친 항목도 출처 연결이 남아 다음 수집에서 중복
        assertThat(paperTestPapers.save("CROSSREF_SECURITY_JOURNALS",
                PaperTestPapers.crossrefPaper("10.9999/invented.1", "An invented broker defense!", PUBLISHED_AT, null),
                collectedAt)).isEqualTo(PaperSaveOutcome.DUPLICATE);
    }

    @Test
    void fillsAbstractIntoTitleOnlyPaperFromLaterSource() {
        Instant collectedAt = Instant.now();
        paperTestPapers.save("CROSSREF_SECURITY_JOURNALS",
                PaperTestPapers.crossrefPaper("10.9999/invented.2", "Toy Side Channel In Fictional Chips", PUBLISHED_AT, null),
                collectedAt);
        Paper titleOnlyPaper = paperTestPapers.findByLandingUrl("https://doi.org/10.9999/invented.2");
        assertThat(titleOnlyPaper.getSummaryStatus()).isEqualTo(PaperSummaryStatus.NO_ABSTRACT);

        PaperSaveOutcome outcome = paperTestPapers.save("ARXIV_CS_CR",
                PaperTestPapers.arxivPaper("2611.00002", "Toy side-channel in fictional chips", PUBLISHED_AT), collectedAt);

        Paper mergedPaper = paperRepository.findById(titleOnlyPaper.getId()).orElseThrow();
        assertThat(outcome).isEqualTo(PaperSaveOutcome.MERGED);
        assertThat(mergedPaper.getSummaryStatus()).isEqualTo(PaperSummaryStatus.PENDING);
        assertThat(mergedPaper.isAbstractRetained()).isTrue();
    }

    @Test
    void savesSummaryAndClearsAbstractOnlyForNonRetainedSources() {
        Instant collectedAt = Instant.now();
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2611.00003", "Imaginary Queue Hardening", PUBLISHED_AT),
                collectedAt);
        paperTestPapers.save("CROSSREF_SECURITY_JOURNALS", PaperTestPapers.crossrefPaper("10.9999/invented.3",
                "A Different Fictional Study", PUBLISHED_AT.minus(Duration.ofDays(1)), PaperTestPapers.INVENTED_ABSTRACT),
                collectedAt);
        given(paperSummarizer.summarize(any())).willReturn(PaperSummaryOutcome.succeeded(acceptedDraft()));

        int doneCount = paperSummaryProcessService.processPendingSummaries();

        Paper arxivPaper = paperTestPapers.findByLandingUrl("https://arxiv.org/abs/2611.00003");
        Paper journalPaper = paperTestPapers.findByLandingUrl("https://doi.org/10.9999/invented.3");
        assertThat(doneCount).isEqualTo(2);
        assertThat(arxivPaper.getSummaryStatus()).isEqualTo(PaperSummaryStatus.DONE);
        assertThat(arxivPaper.getTopicCode()).isEqualTo("SYSTEM_CLOUD");
        assertThat(arxivPaper.getTranslatedTitle()).isEqualTo("가상 메시지 브로커 방어");
        assertThat(arxivPaper.getAbstractText()).isNotNull();
        assertThat(journalPaper.getAbstractText()).isNull();
        assertThat(journalPaper.getAbstractHash()).isNotNull();
        assertThat(journalPaper.findSummary()).map(PaperSummary::oneLine).contains("가상 방어가 공격 성공률 45%를 낮췄어요.");
    }

    @Test
    void failsThreeTimesWithUnsupportedNumberAndRecordsReviewItem() {
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2611.00004", "Made Up Fuzzing Result", PUBLISHED_AT),
                Instant.now());
        PaperSummaryDraft inventedNumberDraft = new PaperSummaryDraft("가상 퍼징 결과",
                new PaperSummary("가상 퍼징이 버그 999개를 찾았어요.", "가상 문제가 있어요.", "가상 방법을 써요.", "가상 결과가 나왔어요.", List.of("퍼징")), "SOFTWARE_VULNERABILITY");
        given(paperSummarizer.summarize(any())).willReturn(PaperSummaryOutcome.succeeded(inventedNumberDraft));
        given(paperSummarizer.repair(any(), any(), any())).willReturn(PaperSummaryOutcome.succeeded(inventedNumberDraft));

        for (int tick = 0; tick < Paper.MAXIMUM_SUMMARY_ATTEMPT_COUNT; tick++) {
            paperSummaryProcessService.processPendingSummaries();
        }

        Paper failedPaper = paperTestPapers.findByLandingUrl("https://arxiv.org/abs/2611.00004");
        Map<String, Object> reviewItem = jdbcTemplate.queryForMap(
                "select target_key, origin, status from review_item where kind_code = 'PAPER_SUMMARY'");
        assertThat(failedPaper.getSummaryStatus()).isEqualTo(PaperSummaryStatus.FAILED);
        assertThat(failedPaper.getSummaryFailureReason()).contains("999");
        assertThat(failedPaper.getAbstractText()).as("다시 요약할 수 있게 검토 전까지 초록 유지").isNotNull();
        assertThat(reviewItem.get("target_key")).isEqualTo("paper:" + failedPaper.getId());
        assertThat(reviewItem.get("origin")).isEqualTo("UNSUPPORTED_NUMBER");
        assertThat(reviewItem.get("status")).isEqualTo("PENDING");
    }

    @Test
    void classifiesTitleOnlyPapersWithRemainingCalls() {
        paperTestPapers.save("CROSSREF_SECURITY_JOURNALS",
                PaperTestPapers.crossrefPaper("10.9999/invented.5", "Fictional Wallet Signature Scheme", PUBLISHED_AT, null),
                Instant.now());
        given(paperTitleClassifier.classify(any(), any()))
                .willReturn(Map.of(0, new PaperTitleClassification("가상 지갑 서명 기법", "CRYPTOGRAPHY")));

        paperSummaryProcessService.processPendingSummaries();

        Paper classifiedPaper = paperTestPapers.findByLandingUrl("https://doi.org/10.9999/invented.5");
        assertThat(classifiedPaper.getSummaryStatus()).isEqualTo(PaperSummaryStatus.NO_ABSTRACT);
        assertThat(classifiedPaper.getTranslatedTitle()).isEqualTo("가상 지갑 서명 기법");
        assertThat(classifiedPaper.getTopicCode()).isEqualTo("CRYPTOGRAPHY");
        assertThat(classifiedPaper.getTitleClassifiedAt()).isNotNull();
    }

    // 초록에 있는 수치(45.0 > 45)만 쓴 초안
    private static PaperSummaryDraft acceptedDraft() {
        return new PaperSummaryDraft("가상 메시지 브로커 방어", new PaperSummary("가상 방어가 공격 성공률 45%를 낮췄어요.",
                "가상 브로커를 노리는 공격을 다뤄요.", "입력 검사와 응답 검사를 겹쳐 뒀어요.", "합성 시도 664건을 막았어요.", List.of("메시지 브로커", "방어")),
                "SYSTEM_CLOUD");
    }
}
