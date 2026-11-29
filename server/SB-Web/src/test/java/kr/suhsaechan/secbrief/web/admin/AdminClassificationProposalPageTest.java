package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysis;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.ai.ArticleAiResultRecorder;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 분류 현황 후보 탭 겉모습·동작 고정 (DB, #168 공통 검토 큐로 옮기기 전후 같음): 후보는 AI 결과 기록으로만 쌓음
 * 확인 3개: 대기 표(추천·나온 곳·근거 수·승인 기본 코드·합칠 항목), 종류 필터, 처리(합치기·무시) > 안내·감사 기록·최근 처리 표·다시 처리 거부
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminClassificationProposalPageTest extends PostgresContainerTestSupport {

    private static final Instant NOW = Instant.parse("2026-11-23T00:00:00Z");
    private static final String PROPOSALS_PATH = "/admin/classification?tab=proposals";
    private static final String NEW_TOPIC_NAME = "Malware Family";
    private static final String PRODUCT_SUBJECT_NAME = "Oracle Hyperion";
    private static final String MERGE_TARGET_PRODUCT_CODE = "oracle-weblogic";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ArticleAiResultRecorder recorder;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private TagCatalogProvider tagCatalogProvider;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final String adminUsername = AdminTestAccounts.randomUsername();
    private String originalMergeTargetTerms;
    private int savedCount;

    @BeforeEach
    void recordProposals() {
        articleRepository.deleteAll();
        clearReviewQueue();
        originalMergeTargetTerms = jdbcTemplate.queryForObject(
                "select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?", String.class, MERGE_TARGET_PRODUCT_CODE);
        // 주제 후보 1개 (근거 기사 3건 = 추천) + 제품 후보 1개 (제목 속 이름, 근거 1건)
        for (int index = 0; index < 3; index++) {
            recorder.recordSuccess(saveArticle(ArticleKind.NEWS, SourceCode.THE_HACKER_NEWS, "Malware wave " + index).getId(),
                    new ArticleTitleAnalysis("GENERAL", null, ArticleImportance.ROUTINE, null, List.of(), null, NEW_TOPIC_NAME, null));
        }
        recorder.recordSuccess(saveArticle(ArticleKind.VULNERABILITY, SourceCode.NVD, "Oracle Hyperion flaw").getId(),
                new ArticleTitleAnalysis("VULNERABILITY", null, ArticleImportance.ROUTINE, PRODUCT_SUBJECT_NAME, List.of(), null));
    }

    @AfterEach
    void restoreCatalog() {
        clearReviewQueue();
        jdbcTemplate.update("update catalog_tag set match_terms = ? where kind = 'PRODUCT' and code = ?",
                originalMergeTargetTerms, MERGE_TARGET_PRODUCT_CODE);
        tagCatalogProvider.invalidate();
    }

    @Test
    void pendingTableShowsHighlightOriginEvidenceAndActionForms() throws Exception {
        getAsAdmin(PROPOSALS_PATH)
                .andExpect(content().string(containsString(NEW_TOPIC_NAME)))
                .andExpect(content().string(containsString(PRODUCT_SUBJECT_NAME)))
                .andExpect(content().string(containsString("추천")))
                .andExpect(content().string(containsString("근거 기사 3건 이상이면 추천이에요")))
                .andExpect(content().string(containsString("AI 가 낸 이름")))
                .andExpect(content().string(containsString("제목 속 이름")))
                .andExpect(content().string(containsString(">3건<")))
                .andExpect(content().string(containsString(">1건<")))
                // 승인 기본 코드 (주제는 UPPER_SNAKE, 제품은 소문자-하이픈) + 종류별 칸
                .andExpect(content().string(containsString("value=\"MALWARE_FAMILY\"")))
                .andExpect(content().string(containsString("value=\"oracle-hyperion\"")))
                .andExpect(content().string(containsString("코드 (예: MALWARE)")))
                .andExpect(content().string(containsString("AI 설명 (영어 한 줄)")))
                .andExpect(content().string(containsString("인기 묶음")))
                .andExpect(content().string(containsString("Oracle WebLogic (oracle-weblogic)")))
                .andExpect(content().string(containsString("새 항목으로 승인")))
                .andExpect(content().string(containsString("기존 항목에 합치기")))
                .andExpect(content().string(containsString("이름이 다시 나와도 대기로 올리지 않아요.")))
                // 숫자 카드: 대기 2개, 추천 1개
                .andExpect(content().string(containsString("2개")))
                .andExpect(content().string(containsString("추천 1개 (근거 기사 3건 이상)")));
        getAsAdmin(PROPOSALS_PATH + "&kind=PRODUCT")
                .andExpect(content().string(containsString(PRODUCT_SUBJECT_NAME)))
                .andExpect(content().string(not(containsString(NEW_TOPIC_NAME))));
    }

    @Test
    void mergeAndIgnoreShowMessageAuditAndResolvedRows() throws Exception {
        long productItemId = findItemId(PRODUCT_SUBJECT_NAME);
        long topicItemId = findItemId(NEW_TOPIC_NAME);

        postProcess(productItemId, "merge", Map.of("targetCode", MERGE_TARGET_PRODUCT_CODE))
                .andExpect(redirectedUrl(PROPOSALS_PATH))
                .andExpect(flash().attribute("flashMessage", "기존 항목에 합치고 기사 1건을 다시 분류해요"));
        postProcess(topicItemId, "ignore", Map.of())
                .andExpect(redirectedUrl(PROPOSALS_PATH))
                .andExpect(flash().attribute("flashMessage", "「" + NEW_TOPIC_NAME + "」 후보를 무시했어요"));
        // 이미 처리한 후보는 다시 처리하지 않음
        postProcess(productItemId, "ignore", Map.of())
                .andExpect(flash().attribute("flashError", containsString("이미 처리한 후보예요")));

        assertThat(jdbcTemplate.queryForObject("select detail from admin_audit_log where admin_username = ? "
                + "and action = 'CATALOG_PROPOSAL_MERGE' and target_id = ?", String.class, adminUsername,
                String.valueOf(productItemId))).isEqualTo("target=" + MERGE_TARGET_PRODUCT_CODE + ", articles=1");
        assertThat(jdbcTemplate.queryForObject("select count(*) from admin_audit_log where admin_username = ? "
                + "and action = 'CATALOG_PROPOSAL_IGNORE' and target_id = ?", Long.class, adminUsername,
                String.valueOf(topicItemId))).isEqualTo(1);
        getAsAdmin(PROPOSALS_PATH)
                .andExpect(content().string(containsString("합침 " + MERGE_TARGET_PRODUCT_CODE)))
                .andExpect(content().string(containsString("최근 처리한 후보")))
                .andExpect(content().string(containsString("대기 중인 후보가 없어요")));
    }

    // 후보 처리 요청 (처리 메뉴의 폼과 같은 주소)
    private ResultActions postProcess(long itemId, String actionCode, Map<String, String> parameters) throws Exception {
        var request = post("/admin/reviews/items/" + itemId + "/actions/" + actionCode)
                .param("returnTo", PROPOSALS_PATH)
                .with(user(adminUsername).roles("ADMIN")).with(csrf());
        parameters.forEach(request::param);
        return mockMvc.perform(request);
    }

    private long findItemId(String displayName) {
        return jdbcTemplate.queryForObject("select id from review_item where display_name = ?", Long.class, displayName);
    }

    private void clearReviewQueue() {
        jdbcTemplate.update("delete from review_item where kind_code like 'CATALOG_%'");
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(adminUsername).roles("ADMIN")));
    }

    private Article saveArticle(ArticleKind kind, String sourceCode, String title) {
        savedCount++;
        Source source = sourceRepository.findByCode(sourceCode).orElseThrow();
        return articleRepository.save(Article.create(source, new ArticleDraft(kind, ArticleRegion.OVERSEAS, title,
                "https://example.test/proposal-page/" + System.nanoTime() + "-" + savedCount, source.getDisplayName(), NOW,
                false, null, null, null, false, false), NOW));
    }
}
