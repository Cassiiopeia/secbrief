package kr.suhsaechan.secbrief.web.advisory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysis;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationService;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.admin.classification.AdminClassificationService;
import kr.suhsaechan.secbrief.application.ai.ArticleAiResultRecorder;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewProcessOutcome;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 새 분류 후보 흐름 (DB, #144 · 공통 검토 큐 #168): AI 결과 기록 > 후보 쌓기(같은 이름은 하나로) > 승인·합치기·무시 > 근거 기사 재분류
 */
@SpringBootTest
@ActiveProfiles("test")
class CatalogProposalFlowTest extends PostgresContainerTestSupport {

    private static final Instant NOW = Instant.parse("2026-11-23T00:00:00Z");
    private static final String NEW_TOPIC_CODE = "MALWARE";
    // 합치기 대상 제품 (테스트 뒤 분류 낱말 되돌림)
    private static final String MERGE_TARGET_PRODUCT_CODE = "oracle-weblogic";
    private static final String ADMIN_USERNAME = "flow-admin";

    @Autowired
    private ArticleAiResultRecorder recorder;
    @Autowired
    private AdminClassificationService adminClassificationService;
    @Autowired
    private ReviewQueueService reviewQueueService;
    @Autowired
    private ArticleClassificationService articleClassificationService;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private TagCatalogProvider tagCatalogProvider;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String originalMergeTargetTerms;

    @BeforeEach
    void clearProposals() {
        articleRepository.deleteAll();
        jdbcTemplate.update("delete from review_item where kind_code like 'CATALOG_%'");
        originalMergeTargetTerms = jdbcTemplate.queryForObject(
                "select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?", String.class, MERGE_TARGET_PRODUCT_CODE);
    }

    @AfterEach
    void restoreCatalog() {
        jdbcTemplate.update("delete from review_item where kind_code like 'CATALOG_%'");
        jdbcTemplate.update("delete from catalog_topic where code = ?", NEW_TOPIC_CODE);
        jdbcTemplate.update("update catalog_tag set match_terms = ? where kind = 'PRODUCT' and code = ?",
                originalMergeTargetTerms, MERGE_TARGET_PRODUCT_CODE);
        tagCatalogProvider.invalidate();
    }

    @Test
    void sameNewTopicNameBecomesOneProposalAndApprovalMovesArticles() {
        long firstNewsId = saveNews("Vinci RAT found in Microsoft Store apps", "https://example.test/rat-1");
        long secondNewsId = saveNews("Remus malware steals Gmail messages", "https://example.test/rat-2");

        recorder.recordSuccess(firstNewsId, analysisWithNewTopic("악성코드"));
        recorder.recordSuccess(secondNewsId, analysisWithNewTopic("악성 코드"));

        List<Map<String, Object>> proposals = jdbcTemplate.queryForList(
                "select i.id, i.kind_code, i.status, i.evidence_count, count(e.article_id) as article_count from review_item i "
                        + "join review_item_evidence e on e.item_id = i.id group by i.id");
        assertThat(proposals).singleElement().satisfies(proposal -> {
            assertThat(proposal.get("kind_code")).isEqualTo("CATALOG_TOPIC");
            assertThat(proposal.get("evidence_count")).isEqualTo(2);
            assertThat(proposal.get("status")).isEqualTo("PENDING");
            assertThat(proposal.get("article_count")).isEqualTo(2L);
        });
        assertThat(topicOf(firstNewsId)).isEqualTo("GENERAL");

        long proposalId = ((Number) proposals.get(0).get("id")).longValue();
        ReviewProcessOutcome outcome = process(proposalId, "approve",
                Map.of("code", NEW_TOPIC_CODE, "name", "악성코드", "aiDescription", "malware families, RATs"));

        assertThat(outcome.result().detail()).isEqualTo("code=" + NEW_TOPIC_CODE + ", articles=2");
        assertThat(topicOf(firstNewsId)).isEqualTo(NEW_TOPIC_CODE);
        assertThat(topicOf(secondNewsId)).isEqualTo(NEW_TOPIC_CODE);
        assertThat(jdbcTemplate.queryForMap("select status, resolution_action, resolved_target from review_item where id = ?",
                proposalId)).containsEntry("status", "RESOLVED").containsEntry("resolution_action", "approve")
                .containsEntry("resolved_target", NEW_TOPIC_CODE);
        // 승인한 이름은 별칭: 다음 기사는 후보 없이 바로 새 주제로
        long thirdNewsId = saveNews("SYS010 malware abuses browser management", "https://example.test/rat-3");
        recorder.recordSuccess(thirdNewsId, analysisWithNewTopic("악성코드"));
        assertThat(topicOf(thirdNewsId)).isEqualTo(NEW_TOPIC_CODE);
        assertThatThrownBy(() -> process(proposalId, "ignore", Map.of())).isInstanceOf(CustomException.class);
    }

    @Test
    void subjectWithoutProductBecomesProductProposalAndMergeReclassifies() {
        long vulnerabilityId = saveVulnerability("Oracle Hyperion Financial Management flaw allows takeover");

        recorder.recordSuccess(vulnerabilityId, new ArticleTitleAnalysis("VULNERABILITY", null, ArticleImportance.ROUTINE,
                "Oracle Hyperion", List.of(), null));

        Map<String, Object> proposal = jdbcTemplate.queryForMap("select id, kind_code, origin, display_name from review_item");
        assertThat(proposal).containsEntry("kind_code", "CATALOG_PRODUCT").containsEntry("origin", "SUBJECT")
                .containsEntry("display_name", "Oracle Hyperion");
        assertThat(productOf(vulnerabilityId)).isNull();

        ReviewProcessOutcome outcome = process(((Number) proposal.get("id")).longValue(), "merge",
                Map.of("targetCode", MERGE_TARGET_PRODUCT_CODE));
        articleClassificationService.classifyPendingBatch();

        assertThat(outcome.result().message()).isEqualTo("기존 항목에 합치고 기사 1건을 다시 분류해요");
        assertThat(productOf(vulnerabilityId)).isEqualTo(MERGE_TARGET_PRODUCT_CODE);
        assertThat(jdbcTemplate.queryForObject("select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?",
                String.class, MERGE_TARGET_PRODUCT_CODE)).endsWith("Oracle Hyperion");
    }

    @Test
    void ignoredProposalCollectsArticlesWithoutComingBack() {
        long firstNewsId = saveNews("Acme earns workplace award", "https://example.test/award-1");
        recorder.recordSuccess(firstNewsId, analysisWithNewTopic("기업 소식"));
        long proposalId = jdbcTemplate.queryForObject("select id from review_item", Long.class);

        process(proposalId, "ignore", Map.of());
        long secondNewsId = saveNews("Beta earns workplace award", "https://example.test/award-2");
        recorder.recordSuccess(secondNewsId, analysisWithNewTopic("기업소식"));

        assertThat(jdbcTemplate.queryForObject("select status from review_item where id = ?", String.class, proposalId))
                .isEqualTo("IGNORED");
        assertThat(jdbcTemplate.queryForObject("select count(*) from review_item_evidence where item_id = ?",
                Integer.class, proposalId)).isEqualTo(2);
        assertThat(topicOf(secondNewsId)).isEqualTo("GENERAL");
    }

    @Test
    void generalTopicReanalysisQueuesOnlyRecentGeneralArticles() {
        long generalNewsId = saveNews("Company opens new office", "https://example.test/office");
        recorder.recordSuccess(generalNewsId, analysisWithNewTopic(null));
        long ransomwareNewsId = saveNews("Ransomware hits city hall", "https://example.test/ransom");
        recorder.recordSuccess(ransomwareNewsId, new ArticleTitleAnalysis("RANSOMWARE", null, ArticleImportance.ROUTINE, null));
        jdbcTemplate.update("update article set published_at = now()");

        int requestedCount = adminClassificationService.requestGeneralTopicReanalysis();

        assertThat(requestedCount).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select ai_status from article where id = ?", String.class, generalNewsId))
                .isEqualTo("PENDING");
        assertThat(jdbcTemplate.queryForObject("select ai_status from article where id = ?", String.class, ransomwareNewsId))
                .isEqualTo("DONE");
    }

    @Test
    void missingTranslationReanalysisQueuesOnlyOverseasArticlesWithoutTranslatedTitle() {
        long untranslatedNewsId = saveNews("Retailer exposes data of 14 Million customers", "https://example.test/retailer");
        recorder.recordSuccess(untranslatedNewsId, new ArticleTitleAnalysis("RANSOMWARE", null, ArticleImportance.ROUTINE, null));
        long translatedNewsId = saveNews("Ransomware hits city hall", "https://example.test/city-hall");
        recorder.recordSuccess(translatedNewsId,
                new ArticleTitleAnalysis("RANSOMWARE", "랜섬웨어가 시청을 덮쳤어요", ArticleImportance.ROUTINE, null));
        jdbcTemplate.update("update article set published_at = now()");

        int requestedCount = adminClassificationService.requestMissingTranslationReanalysis();

        assertThat(requestedCount).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select ai_status from article where id = ?", String.class, untranslatedNewsId))
                .isEqualTo("PENDING");
        assertThat(jdbcTemplate.queryForObject("select ai_status from article where id = ?", String.class, translatedNewsId))
                .isEqualTo("DONE");
    }

    private ReviewProcessOutcome process(long itemId, String actionCode, Map<String, String> values) {
        return reviewQueueService.process(itemId, actionCode, new ReviewActionInput(values), ADMIN_USERNAME);
    }

    private static ArticleTitleAnalysis analysisWithNewTopic(String newTopicName) {
        return new ArticleTitleAnalysis("GENERAL", null, ArticleImportance.ROUTINE, null, List.of(), null, newTopicName, null);
    }

    private long saveNews(String title, String url) {
        Source source = sourceRepository.findByCode(SourceCode.THE_HACKER_NEWS).orElseThrow();
        return articleRepository.save(Article.create(source, new ArticleDraft(ArticleKind.NEWS, ArticleRegion.OVERSEAS,
                title, url, "The Hacker News", NOW, false, null, null, null, false, false), NOW)).getId();
    }

    private long saveVulnerability(String title) {
        Source source = sourceRepository.findByCode(SourceCode.NVD).orElseThrow();
        return articleRepository.save(Article.create(source, new ArticleDraft(ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS,
                title, "https://example.test/nvd-1", "NVD", NOW, false, null, null, null, false, false), NOW)).getId();
    }

    private String topicOf(long articleId) {
        return jdbcTemplate.queryForObject("select topic from article where id = ?", String.class, articleId);
    }

    private String productOf(long articleId) {
        return jdbcTemplate.queryForObject("select product_code from article where id = ?", String.class, articleId);
    }
}
