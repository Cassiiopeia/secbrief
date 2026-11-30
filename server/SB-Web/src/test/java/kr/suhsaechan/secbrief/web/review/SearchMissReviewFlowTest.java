package kr.suhsaechan.secbrief.web.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.search.ArticleSearchService;
import kr.suhsaechan.secbrief.application.search.SearchQueryStatsCounter;
import kr.suhsaechan.secbrief.application.search.SearchQueryStatsFlushService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewProcessOutcome;
import kr.suhsaechan.secbrief.common.review.ReviewQueueService;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 검색 실패 검색어 흐름 (DB, #166 · 공통 검토 큐 #168): 0건 검색 > 집계 저장 > 큐 근거 > 별칭 추가 > 같은 검색어 바로 결과
 * 그 밖 3개: 개인 식별 검색어는 세지 않음, 무시 기한이 지나면 다시 대기, 이전 서버의 분류 후보 기록은 트리거로 공통 큐에
 */
@SpringBootTest
@ActiveProfiles("test")
class SearchMissReviewFlowTest extends PostgresContainerTestSupport {

    private static final String ADMIN_USERNAME = "search-miss-admin";
    private static final String MISSED_QUERY = "웹 로직";
    private static final String ALIAS_TARGET_PRODUCT_CODE = "oracle-weblogic";

    @Autowired
    private ArticleSearchService articleSearchService;
    @Autowired
    private SearchQueryStatsCounter searchQueryStatsCounter;
    @Autowired
    private SearchQueryStatsFlushService searchQueryStatsFlushService;
    @Autowired
    private ReviewQueueService reviewQueueService;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private TagCatalogProvider tagCatalogProvider;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private String originalAliasTargetTerms;

    @BeforeEach
    void clearQueue() {
        articleRepository.deleteAll();
        searchQueryStatsCounter.drain();
        jdbcTemplate.update("delete from review_item");
        jdbcTemplate.update("delete from search_query_daily");
        originalAliasTargetTerms = jdbcTemplate.queryForObject(
                "select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?", String.class, ALIAS_TARGET_PRODUCT_CODE);
    }

    @AfterEach
    void restoreCatalog() {
        jdbcTemplate.update("delete from review_item");
        jdbcTemplate.update("delete from search_query_daily");
        jdbcTemplate.update("delete from catalog_proposal");
        jdbcTemplate.update("update catalog_tag set match_terms = ? where kind = 'PRODUCT' and code = ?",
                originalAliasTargetTerms, ALIAS_TARGET_PRODUCT_CODE);
        tagCatalogProvider.invalidate();
    }

    @Test
    void missedQueryBecomesReviewItemAndAliasMakesItFindArticles() {
        Article weblogicArticle = new ArticleTestWriter(articleRepository, sourceRepository).saveNews(Instant.now(), "GENERAL");
        jdbcTemplate.update("update article set title = 'Oracle 패치 묶음 발표', product_code = ? where id = ?",
                ALIAS_TARGET_PRODUCT_CODE, weblogicArticle.getId());

        // 0건 검색 2번 + 다른 낱말로 바로 다시 검색 1번 (입력 중 앞부분은 세지 않음)
        assertThat(searchAndRecord(MISSED_QUERY, null)).isZero();
        assertThat(searchAndRecord("웹로직", null)).isZero();
        searchAndRecord("오라클 패치", MISSED_QUERY);
        searchAndRecord("웹로직 서버", "웹로직");
        searchQueryStatsFlushService.flush();

        assertThat(jdbcTemplate.queryForMap("select display_query, search_count, zero_result_count, refined_count "
                + "from search_query_daily where query_key = '웹로직'"))
                .containsEntry("display_query", "웹 로직").containsEntry("search_count", 2)
                .containsEntry("zero_result_count", 2).containsEntry("refined_count", 1);
        Map<String, Object> reviewItemRow = jdbcTemplate.queryForMap(
                "select id, status, evidence_count from review_item where kind_code = 'SEARCH_MISS' and target_key = '웹로직'");
        assertThat(reviewItemRow).containsEntry("status", "PENDING").containsEntry("evidence_count", 3);
        long itemId = ((Number) reviewItemRow.get("id")).longValue();

        ReviewProcessOutcome outcome = reviewQueueService.process(itemId, "add-alias",
                new ReviewActionInput(Map.of("aliasTarget", "PRODUCT:" + ALIAS_TARGET_PRODUCT_CODE)), ADMIN_USERNAME);

        assertThat(outcome.result().message()).isEqualTo("「웹 로직」 검색어를 처리했어요. 이제 이 검색어로 소식 1건이 나와요");
        assertThat(outcome.result().resolvedTarget()).isEqualTo("PRODUCT:" + ALIAS_TARGET_PRODUCT_CODE);
        assertThat(articleSearchService.search("웹로직", null).items()).singleElement()
                .satisfies(article -> assertThat(article.id()).isEqualTo(weblogicArticle.getId()));
        assertThat(jdbcTemplate.queryForObject("select match_terms from catalog_tag where kind = 'PRODUCT' and code = ?",
                String.class, ALIAS_TARGET_PRODUCT_CODE)).endsWith("웹 로직");
        assertThat(jdbcTemplate.queryForObject("select count(*) from review_action_log where item_id = ? and action = 'add-alias'",
                Long.class, itemId)).isEqualTo(1);
        assertThatThrownBy(() -> reviewQueueService.process(itemId, "ignore", ReviewActionInput.empty(), ADMIN_USERNAME))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void personalQueriesAreNotCounted() {
        searchQueryStatsCounter.record("someone@example.com", 0, null);
        searchQueryStatsCounter.record("010-1234-5678", 0, null);
        searchQueryStatsCounter.record("192.168.0.10", 0, null);
        searchQueryStatsCounter.record("CVE-2026-123456", 0, null);
        searchQueryStatsFlushService.flush();

        // CVE 번호는 집계에만 남고 큐에는 오르지 않음
        assertThat(jdbcTemplate.queryForList("select query_key from search_query_daily", String.class))
                .containsExactly("cve2026123456");
        assertThat(jdbcTemplate.queryForObject("select count(*) from review_item", Long.class)).isZero();
    }

    @Test
    void ignoredQueryComesBackAfterIgnoreDays() {
        searchQueryStatsCounter.record("없는 제품", 0, null);
        searchQueryStatsFlushService.flush();
        long itemId = jdbcTemplate.queryForObject("select id from review_item where kind_code = 'SEARCH_MISS'", Long.class);
        reviewQueueService.process(itemId, "ignore", ReviewActionInput.empty(), ADMIN_USERNAME);
        assertThat(jdbcTemplate.queryForObject("select ignored_until > now() + interval '29 days' from review_item where id = ?",
                Boolean.class, itemId)).isTrue();

        // 기한 안: 근거만 더함 > 기한 지남: 다시 대기 + 처리 기록
        searchQueryStatsCounter.record("없는 제품", 0, null);
        searchQueryStatsFlushService.flush();
        assertThat(statusOf(itemId)).isEqualTo("IGNORED");
        jdbcTemplate.update("update review_item set ignored_until = now() - interval '1 minute' where id = ?", itemId);
        searchQueryStatsCounter.record("없는 제품", 0, null);
        searchQueryStatsFlushService.flush();

        assertThat(statusOf(itemId)).isEqualTo("PENDING");
        assertThat(jdbcTemplate.queryForList("select action from review_action_log where item_id = ? order by id",
                String.class, itemId)).containsExactly("ignore", "reopen");
    }

    @Test
    void previousServerCatalogProposalIsMirroredIntoReviewQueue() {
        Article article = new ArticleTestWriter(articleRepository, sourceRepository).saveNews(Instant.now(), "GENERAL");
        jdbcTemplate.update("insert into catalog_proposal (kind, normalized_name, display_name, source, status, first_seen_at, last_seen_at) "
                + "values ('FIELD', '이전서버분야', '이전 서버 분야', 'AI', 'PENDING', now(), now())");
        jdbcTemplate.update("insert into catalog_proposal_article (proposal_id, article_id, linked_at) "
                + "select id, ?, now() from catalog_proposal", article.getId());

        assertThat(jdbcTemplate.queryForMap("select display_name, origin, status, evidence_count from review_item "
                + "where kind_code = 'CATALOG_FIELD' and target_key = '이전서버분야'"))
                .containsEntry("display_name", "이전 서버 분야").containsEntry("origin", "AI")
                .containsEntry("status", "PENDING").containsEntry("evidence_count", 1);
    }

    // 검색 + 집계 (검색 API 와 같은 순서), 반환은 결과 수
    private int searchAndRecord(String query, String previousQuery) {
        int resultCount = articleSearchService.search(query, null).items().size();
        searchQueryStatsCounter.record(query, resultCount, previousQuery);
        return resultCount;
    }

    private String statusOf(long itemId) {
        return jdbcTemplate.queryForObject("select status from review_item where id = ?", String.class, itemId);
    }
}
