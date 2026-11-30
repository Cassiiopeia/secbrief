package kr.suhsaechan.secbrief.web.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchResult;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetcher;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.summary.AffectedTarget;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.application.summary.ArticleSummaryResultRecorder;
import kr.suhsaechan.secbrief.application.summary.quality.BriefQualityBatchService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 의심 브리핑 흐름 (DB, #164 · 공통 검토 큐 #168): 브리핑 저장 > 커밋 뒤 점검 > 의심 값마다 근거 > 숨기기(앱은 원문 링크만)·다시 쓰기·문제 없음
 * 그 밖: 원문과 맞는 브리핑은 큐에 안 올림, 그 사이 바뀐 브리핑은 숨기지 않음, 일괄 점검(원문 글 다시 받기), 관리자 화면 근거 표시
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BriefQualityReviewFlowTest extends PostgresContainerTestSupport {

    private static final String ADMIN_USERNAME = AdminTestAccounts.randomUsername();
    private static final Instant NOW = Instant.parse("2026-11-29T00:00:00Z");
    private static final String SOURCE_TEXT = "Attackers exploit CVE-2026-1001 in Example Router before 4.8.2. Fixed in 4.8.2.";
    private static final ArticleBrief GROUNDED_BRIEF = new ArticleBrief("Example Router 결함이 악용되고 있어요.",
            "공격자가 Example Router 4.8.2 이전 버전의 CVE-2026-1001 결함을 악용하고 있어요.", null,
            List.of(new AffectedTarget("Example Router", "4.8.2 미만")), List.of("4.8.2 이상으로 올리세요."));
    private static final ArticleBrief SUSPICIOUS_BRIEF = new ArticleBrief("Example Router 결함이 악용되고 있어요.",
            "공격자가 Example Router 4.9.1 이전 버전의 CVE-2026-1001 결함을 악용하고 있어요.", null,
            List.of(new AffectedTarget("Example Router", "4.9.0 미만")), List.of("4.8.2 이상으로 올리세요."));

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private ArticleSummaryResultRecorder articleSummaryResultRecorder;
    @Autowired
    private ReviewQueueService reviewQueueService;
    @Autowired
    private BriefQualityBatchService briefQualityBatchService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoBean
    private SourceTextRefetcher sourceTextRefetcher;

    @BeforeEach
    void clearTables() {
        articleRepository.deleteAll();
        jdbcTemplate.update("delete from review_item");
        jdbcTemplate.update("delete from brief_quality_check");
    }

    @AfterEach
    void clearQueue() {
        jdbcTemplate.update("delete from review_item");
        articleRepository.deleteAll();
    }

    @Test
    void suspiciousBriefBecomesReviewItemAndHideLeavesOnlySourceLink() throws Exception {
        long articleId = saveBriefedArticle("hide", SUSPICIOUS_BRIEF);

        Map<String, Object> reviewItem = findReviewItem(articleId);
        assertThat(reviewItem).containsEntry("status", "PENDING").containsEntry("origin", "SAVE").containsEntry("evidence_count", 2);
        assertThat(jdbcTemplate.queryForList("select sample_text from review_item_evidence where item_id = ? order by sample_text",
                String.class, reviewItem.get("id"))).containsExactly("[버전] 무슨 일 「4.9.1」 · 원문·사실 값에 없음",
                "[버전] 영향 대상 조건 「4.9.0」 · 원문·사실 값에 없음");
        assertThat(jdbcTemplate.queryForMap("select check_trigger, check_scope, suspicion_count, suspicion_kinds "
                + "from brief_quality_check where article_id = ?", articleId))
                .containsEntry("check_trigger", "SAVE").containsEntry("check_scope", "FULL")
                .containsEntry("suspicion_count", 2).containsEntry("suspicion_kinds", "VERSION_NOT_IN_SOURCE");

        // 관리자 화면: 큐(제목이 미리보기 링크) + 미리보기 근거
        getAsAdmin("/admin/briefings/quality").andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/admin/briefings/" + articleId + "\"")))
                .andExpect(content().string(containsString("[버전] 무슨 일 「4.9.1」")))
                .andExpect(content().string(containsString("숨기고 원문 링크만")));
        getAsAdmin("/admin/briefings/" + articleId).andExpect(content().string(containsString("의심 2개")))
                .andExpect(content().string(containsString("[버전] 영향 대상 조건 「4.9.0」 · 원문·사실 값에 없음")));
        getAsAdmin("/admin/briefings").andExpect(content().string(containsString("의심 브리핑 검토 대기")));

        reviewQueueService.process(itemId(reviewItem), "hide", ReviewActionInput.empty(), ADMIN_USERNAME);

        assertThat(jdbcTemplate.queryForObject("select summary_hidden_at is not null from article where id = ?", Boolean.class,
                articleId)).isTrue();
        mockMvc.perform(get("/api/v1/articles/" + articleId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.brief").doesNotExist())
                .andExpect(jsonPath("$.data.article.originalUrl").exists());
        getAsAdmin("/admin/briefings/" + articleId).andExpect(content().string(containsString("앱에서 숨김")))
                .andExpect(content().string(containsString("다시 보이기")));
    }

    @Test
    void sameValueInSeveralFieldsIsOneEvidenceAndNotRecommended() throws Exception {
        // 같은 값 4.9.1 이 무슨 일·영향 대상 조건 2곳 > 근거 1개 (#184)
        long articleId = saveBriefedArticle("same-value", new ArticleBrief(SUSPICIOUS_BRIEF.oneLine(),
                SUSPICIOUS_BRIEF.whatHappened(), null, List.of(new AffectedTarget("Example Router", "4.9.1 미만")),
                SUSPICIOUS_BRIEF.actions()));

        assertThat(findReviewItem(articleId)).containsEntry("evidence_count", 1);
        assertThat(jdbcTemplate.queryForObject("select suspicion_count from brief_quality_check where article_id = ?",
                Integer.class, articleId)).isEqualTo(1);
        getAsAdmin("/admin/briefings/" + articleId).andExpect(content().string(containsString("의심 1개")))
                .andExpect(content().string(containsString("[버전] 무슨 일·영향 대상 조건 「4.9.1」 · 원문·사실 값에 없음")));
    }

    @Test
    void rewriteRequeuesWithRefetchedSourceTextAndNewBriefIsCheckedAgain() {
        long articleId = saveBriefedArticle("rewrite", SUSPICIOUS_BRIEF);
        long firstItemId = itemId(findReviewItem(articleId));
        when(sourceTextRefetcher.refetch(any())).thenReturn(SourceTextRefetchResult.recovered(SOURCE_TEXT));

        reviewQueueService.process(firstItemId, "rewrite", ReviewActionInput.empty(), ADMIN_USERNAME);

        assertThat(jdbcTemplate.queryForMap("select summary_status, summary_one_line, source_text from article where id = ?",
                articleId)).containsEntry("summary_status", "PENDING").containsEntry("summary_one_line", null)
                .containsEntry("source_text", SOURCE_TEXT);
        // 다시 쓴 브리핑이 또 의심이면 새 검토 대상
        articleSummaryResultRecorder.recordSuccess(articleId, SOURCE_TEXT, new ArticleBrief(SUSPICIOUS_BRIEF.oneLine(),
                SUSPICIOUS_BRIEF.whatHappened().replace("4.9.1", "5.0.0"), null, List.of(), SUSPICIOUS_BRIEF.actions()));
        assertThat(jdbcTemplate.queryForList("select status from review_item where kind_code = 'BRIEF_QUALITY' order by id",
                String.class)).containsExactly("RESOLVED", "PENDING");
    }

    @Test
    void groundedBriefIsNotQueuedAndNoProblemClosesItem() {
        long groundedId = saveBriefedArticle("grounded", GROUNDED_BRIEF);
        assertThat(jdbcTemplate.queryForObject("select count(*) from review_item", Long.class)).isZero();
        assertThat(jdbcTemplate.queryForObject("select suspicion_count from brief_quality_check where article_id = ?",
                Integer.class, groundedId)).isZero();

        long suspiciousId = saveBriefedArticle("no-problem", SUSPICIOUS_BRIEF);
        long itemId = itemId(findReviewItem(suspiciousId));
        reviewQueueService.process(itemId, "no-problem", ReviewActionInput.empty(), ADMIN_USERNAME);
        assertThat(findReviewItem(suspiciousId)).containsEntry("status", "RESOLVED").containsEntry("resolution_action", "no-problem");
    }

    @Test
    void changedBriefIsNotHiddenFromStaleItem() {
        long articleId = saveBriefedArticle("stale", SUSPICIOUS_BRIEF);
        long itemId = itemId(findReviewItem(articleId));
        jdbcTemplate.update("update article set summary_one_line = '바뀐 한 줄 결론이에요.' where id = ?", articleId);

        assertThatThrownBy(() -> reviewQueueService.process(itemId, "hide", ReviewActionInput.empty(), ADMIN_USERNAME))
                .isInstanceOfSatisfying(CustomException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ARTICLE_BRIEF_CHANGED));
        assertThat(jdbcTemplate.queryForObject("select summary_hidden_at is null from article where id = ?", Boolean.class,
                articleId)).isTrue();
    }

    @Test
    void batchChecksUncheckedBriefsWithRefetchedSourceText() throws Exception {
        long articleId = saveBriefedArticle("batch", SUSPICIOUS_BRIEF);
        // 점검 전 상태로 (이전에 저장된 브리핑)
        jdbcTemplate.update("delete from review_item");
        jdbcTemplate.update("delete from brief_quality_check");
        jdbcTemplate.update("update article set summary_quality_checked_at = null where id = ?", articleId);
        when(sourceTextRefetcher.refetch(any())).thenReturn(SourceTextRefetchResult.recovered(SOURCE_TEXT));

        assertThat(briefQualityBatchService.startIfIdle()).isEqualTo(1);
        waitUntilBatchFinished();

        assertThat(findReviewItem(articleId)).containsEntry("origin", "BATCH").containsEntry("status", "PENDING");
        assertThat(jdbcTemplate.queryForObject("select check_trigger from brief_quality_check where article_id = ?", String.class,
                articleId)).isEqualTo("BATCH");
        assertThat(briefQualityBatchService.startIfIdle()).isZero();
        getAsAdmin("/admin/briefings/quality").andExpect(content().string(containsString("마지막 점검 · 1/1건 · 의심 1건")))
                .andExpect(content().string(not(containsString("최근 4주 점검 기록이 없어요"))));
    }

    private long saveBriefedArticle(String slug, ArticleBrief brief) {
        Source source = sourceRepository.findByCode(SourceCode.BLEEPING_COMPUTER).orElseThrow();
        ArticleDraft draft = new ArticleDraft(source.getKind(), ArticleRegion.OVERSEAS, "Example Router flaw exploited " + slug,
                "https://example.test/quality/" + slug + "-" + System.nanoTime(), "Example", NOW, false, null, null, null, false,
                false, null, SOURCE_TEXT, List.of());
        long articleId = articleRepository.save(Article.create(source, draft, NOW)).getId();
        assertThat(articleSummaryResultRecorder.recordSuccess(articleId, SOURCE_TEXT, brief)).isTrue();
        return articleId;
    }

    private Map<String, Object> findReviewItem(long articleId) {
        return jdbcTemplate.queryForMap("select id, status, origin, evidence_count, resolution_action from review_item "
                + "where kind_code = 'BRIEF_QUALITY' and target_key like ? order by id desc limit 1", "article:" + articleId + ":%");
    }

    private static long itemId(Map<String, Object> reviewItem) {
        return ((Number) reviewItem.get("id")).longValue();
    }

    private void waitUntilBatchFinished() throws InterruptedException {
        Instant deadline = Instant.now().plus(Duration.ofSeconds(20));
        while (briefQualityBatchService.isRunning() && Instant.now().isBefore(deadline)) {
            Thread.sleep(50);
        }
        assertThat(briefQualityBatchService.isRunning()).isFalse();
    }

    private org.springframework.test.web.servlet.ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(ADMIN_USERNAME).roles("ADMIN")));
    }
}
