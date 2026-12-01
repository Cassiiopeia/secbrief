package kr.suhsaechan.secbrief.web.paper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummary;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendStatus;
import kr.suhsaechan.secbrief.advisory.paper.PaperTrendWeekRepository;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTrendWriter;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.paper.PaperTrendService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 논문 공개 API (DB): 분야 목록, 목록(분야 조건·커서), 상세(숨기면 404), 어떤 응답에도 초록 원문 없음,
 * 주간 트렌드(건수는 늘, 단락은 게시 뒤에만, 주기 작업은 건수 매번 다시 계산·단락 1번, 문체 규칙에 걸린 자동 초안만 다시 씀)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaperApiFlowTest extends PostgresContainerTestSupport {

    // 초록에만 있는 낱말 (응답에 나오면 초록이 샌 것)
    private static final String ABSTRACT_ONLY_WORD = "synthetic attempts";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PaperSaveService paperSaveService;
    @Autowired
    private PaperRepository paperRepository;
    @Autowired
    private PaperTrendWeekRepository paperTrendWeekRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PaperTrendService paperTrendService;
    @Autowired
    private TransactionTemplate transactionTemplate;
    @MockitoBean
    private PaperTrendWriter paperTrendWriter;

    private PaperTestPapers paperTestPapers;
    private LocalDate lastWeekStartDate;

    @BeforeEach
    void savePapers() {
        paperTestPapers = new PaperTestPapers(paperSaveService, paperRepository, sourceRepository, jdbcTemplate);
        paperTestPapers.clear();
        saveLastWeekPapers();
    }

    // 지난주 논문 3편 (AI·LLM 2, 암호 1) 저장 > 요약 완료 처리
    private void saveLastWeekPapers() {
        lastWeekStartDate = PaperTrendService.toLastCompletedWeekStartDate(Instant.now());
        Instant lastWeekMiddle = lastWeekStartDate.plusDays(2).atStartOfDay(SeoulCalendar.SEOUL).toInstant();
        Instant collectedAt = Instant.now();
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2611.10001", "Invented LLM Guard", lastWeekMiddle),
                collectedAt);
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2611.10002", "Invented Prompt Filter",
                lastWeekMiddle.plusSeconds(3600)), collectedAt);
        paperTestPapers.save("IACR_EPRINT", PaperTestPapers.arxivPaper("2026/9001", "Invented Lattice Bound",
                lastWeekMiddle.plusSeconds(7200)), collectedAt);
        markSummarized("https://arxiv.org/abs/2611.10001", "AI_SECURITY");
        markSummarized("https://arxiv.org/abs/2611.10002", "AI_SECURITY");
        markSummarized("https://arxiv.org/abs/2026/9001", "CRYPTOGRAPHY");
    }

    @Test
    void listsVisibleTopicsInOrder() throws Exception {
        mockMvc.perform(get("/api/v1/papers/topics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.topics[0].code").value("AI_SECURITY"))
                .andExpect(jsonPath("$.data.topics[0].name").value("AI·LLM 보안"))
                .andExpect(jsonPath("$.data.topics", hasSize(11)));
    }

    @Test
    void listsPapersByTopicWithCursorAndNoAbstract() throws Exception {
        mockMvc.perform(get("/api/v1/papers").param("topicCode", "AI_SECURITY").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", hasSize(1)))
                .andExpect(jsonPath("$.data.items[0].title").value("Invented Prompt Filter"))
                .andExpect(jsonPath("$.data.items[0].oneLine").value("가상 한 줄 요약"))
                .andExpect(jsonPath("$.data.items[0].sourceName").value("arXiv cs.CR"))
                .andExpect(jsonPath("$.data.items[0].landingUrl").value("https://arxiv.org/abs/2611.10002"))
                .andExpect(jsonPath("$.data.items[0].isSummaryPending").value(false))
                .andExpect(jsonPath("$.data.nextCursor").isNotEmpty())
                .andExpect(content().string(not(containsString(ABSTRACT_ONLY_WORD))))
                .andExpect(content().string(not(containsString("abstract"))));
    }

    @Test
    void returnsDetailWithKeyPointsAndHidesHiddenPaper() throws Exception {
        Paper paper = paperTestPapers.findByLandingUrl("https://arxiv.org/abs/2611.10001");

        mockMvc.perform(get("/api/v1/papers/{paperId}", paper.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.keyPoints.problem").value("가상 문제"))
                .andExpect(jsonPath("$.data.keywords[0]").value("가상"))
                .andExpect(jsonPath("$.data.summaryStatus").value("DONE"))
                .andExpect(content().string(not(containsString(ABSTRACT_ONLY_WORD))));

        transactionTemplate.executeWithoutResult(status ->
                paperRepository.findById(paper.getId()).orElseThrow().hide(Instant.now()));

        mockMvc.perform(get("/api/v1/papers/{paperId}", paper.getId())).andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/papers").param("topicCode", "AI_SECURITY"))
                .andExpect(jsonPath("$.data.items", hasSize(1)));
    }

    @Test
    void showsTrendCountsAlwaysAndParagraphOnlyAfterPublish() throws Exception {
        given(paperTrendWriter.isAvailable()).willReturn(true);
        given(paperTrendWriter.write(any())).willReturn(Optional.of("가상 방어 연구가 많았어요."));

        int writtenCount = paperTrendService.generateWeek(lastWeekStartDate);

        assertThat(writtenCount).isEqualTo(2);
        mockMvc.perform(get("/api/v1/papers/trends"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.weekStartDate").value(lastWeekStartDate.toString()))
                .andExpect(jsonPath("$.data.totalPaperCount").value(3))
                .andExpect(jsonPath("$.data.topics[0].topicCode").value("AI_SECURITY"))
                .andExpect(jsonPath("$.data.topics[0].paperCount").value(2))
                .andExpect(jsonPath("$.data.topics[0].trendSummary").isEmpty())
                .andExpect(jsonPath("$.data.topics[0].representativePapers", hasSize(2)));

        transactionTemplate.executeWithoutResult(status -> paperTrendWeekRepository
                .findByWeekStartDateAndTopicCode(lastWeekStartDate, "AI_SECURITY").orElseThrow()
                .publish("tester", Instant.now()));

        mockMvc.perform(get("/api/v1/papers/trends").param("weekStartDate", lastWeekStartDate.toString()))
                .andExpect(jsonPath("$.data.topics[0].trendSummary").value("가상 방어 연구가 많았어요."));
        mockMvc.perform(get("/api/v1/papers/trends").param("weekStartDate", "2001-01-01"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("PAPER_TREND_NOT_FOUND"));
        assertThat(paperTrendWeekRepository.findByWeekStartDateAndTopicCode(lastWeekStartDate, "CRYPTOGRAPHY"))
                .map(trendWeek -> trendWeek.getStatus()).contains(PaperTrendStatus.DRAFT);
    }

    @Test
    void refreshesLastWeekCountsAfterPapersArriveAndWritesSummaryOnce() throws Exception {
        given(paperTrendWriter.isAvailable()).willReturn(true);
        given(paperTrendWriter.write(any())).willReturn(Optional.of("가상 방어 연구가 많았어요."));

        // 수집 전 주기 작업: 0건 행 생성 (#209 운영 상태)
        paperTestPapers.clear();
        assertThat(paperTrendService.refreshLastWeek()).isZero();
        mockMvc.perform(get("/api/v1/papers/trends"))
                .andExpect(jsonPath("$.data.weekStartDate").value(lastWeekStartDate.toString()))
                .andExpect(jsonPath("$.data.totalPaperCount").value(0));

        // 논문 수집·요약 뒤 다음 주기: 건수 반영, 요약 대기 논문은 분야 없어 세지 않음
        saveLastWeekPapers();
        paperTestPapers.save("ARXIV_CS_CR", PaperTestPapers.arxivPaper("2611.10003", "Invented Pending Paper",
                lastWeekStartDate.plusDays(3).atStartOfDay(SeoulCalendar.SEOUL).toInstant()), Instant.now());
        assertThat(paperTrendService.refreshLastWeek()).isEqualTo(2);
        mockMvc.perform(get("/api/v1/papers/trends"))
                .andExpect(jsonPath("$.data.totalPaperCount").value(3))
                .andExpect(jsonPath("$.data.topics[0].topicCode").value("AI_SECURITY"))
                .andExpect(jsonPath("$.data.topics[0].paperCount").value(2))
                .andExpect(jsonPath("$.data.topics[0].representativePapers", hasSize(2)));

        // 그다음 주기: 건수만 다시 계산, 단락 있는 분야는 AI 다시 부르지 않음
        assertThat(paperTrendService.refreshLastWeek()).isZero();
        verify(paperTrendWriter, times(2)).write(any());
        mockMvc.perform(get("/api/v1/papers/trends")).andExpect(jsonPath("$.data.totalPaperCount").value(3));
    }

    @Test
    void refreshRewritesMemoStyleDraftButKeepsAdminEditedParagraph() {
        given(paperTrendWriter.isAvailable()).willReturn(true);
        given(paperTrendWriter.write(any())).willReturn(Optional.of("가상 방어 연구가 많았음"));
        assertThat(paperTrendService.refreshLastWeek()).isEqualTo(2);

        // 관리자가 암호 분야 단락을 고침 (개조식이어도 덮지 않음)
        transactionTemplate.executeWithoutResult(status -> paperTrendWeekRepository
                .findByWeekStartDateAndTopicCode(lastWeekStartDate, "CRYPTOGRAPHY").orElseThrow()
                .editSummary("관리자가 쓴 단락임", "tester"));
        // 다음 주기 (#213): 해요체가 아닌 자동 초안만 다시 씀
        given(paperTrendWriter.write(any())).willReturn(Optional.of("가상 방어 연구가 많았어요."));

        assertThat(paperTrendService.refreshLastWeek()).isEqualTo(1);
        assertThat(paperTrendWeekRepository.findByWeekStartDateAndTopicCode(lastWeekStartDate, "AI_SECURITY"))
                .map(trendWeek -> trendWeek.getTrendSummary()).contains("가상 방어 연구가 많았어요.");
        assertThat(paperTrendWeekRepository.findByWeekStartDateAndTopicCode(lastWeekStartDate, "CRYPTOGRAPHY"))
                .map(trendWeek -> trendWeek.getTrendSummary()).contains("관리자가 쓴 단락임");
        // 그다음 주기: 해요체 단락은 그대로 (AI 다시 부르지 않음)
        assertThat(paperTrendService.refreshLastWeek()).isZero();
        verify(paperTrendWriter, times(3)).write(any());
    }

    // 요약 완료로 바꿈 (AI 대신 직접)
    private void markSummarized(String landingUrl, String topicCode) {
        Paper paper = paperTestPapers.findByLandingUrl(landingUrl);
        transactionTemplate.executeWithoutResult(status -> paperRepository.findById(paper.getId()).orElseThrow()
                .recordSummarySuccess("가상 한국어 제목", new PaperSummary("가상 한 줄 요약", "가상 문제", "가상 방법", "가상 결과",
                        List.of("가상")), topicCode, Instant.now()));
    }
}
