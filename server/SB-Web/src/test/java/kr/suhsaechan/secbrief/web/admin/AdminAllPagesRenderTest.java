package kr.suhsaechan.secbrief.web.admin;

import java.time.LocalDate;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryDailyUsage;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryUsageBoard;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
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
 * 관리자 화면 전체 렌더링 (DB): 로그인 뒤 화면 전체(#129 의 브리핑·알림 상세·관심 기술·공유 링크·경보 관제판, #193 보안 논문 포함)가 빈 표와 행이 있는 표 모두에서 200 + 틀·제목·좁은 화면 표
 * 행이 있을 때만 그려지는 칸(배지·조각 인자)의 템플릿 오류를 잡음 (#70 에서 행이 있을 때만 500)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAllPagesRenderTest extends PostgresContainerTestSupport {

    private static final String ADMIN_USERNAME = AdminTestAccounts.randomUsername();
    // 수집 실패로 바꿨다가 되돌릴 출처
    private static final String FAILING_SOURCE_CODE = "UBUNTU_USN";
    private static final String HISTORY_CONFIG_KEY = "SUMMARY_DAILY_LIMIT";
    // 사이드바 메뉴 전체 23개 (admin-layout.html 순서): 현황 4 · 수집 5 · 분류 4 · 알림·사용자 5 · 설정·계정 5 (#188, #193)
    private static final List<String> SIDEBAR_MENU_PATHS = List.of("/admin", "/admin/reviews", "/admin/alert-level",
            "/admin/logs", "/admin/sources", "/admin/health", "/admin/briefings", "/admin/source-changes", "/admin/papers",
            "/admin/catalog-tags", "/admin/interests", "/admin/classification", "/admin/stories", "/admin/notices",
            "/admin/alerts", "/admin/share-links", "/admin/feedback", "/admin/search-queries", "/admin/retention", "/admin/accounts", "/admin/settings",
            "/admin/ai-keys", "/admin/ai-calls", "/admin/audit", "/admin/password");
    // 행 있는 화면 확인용 값 (요약 실패 사유, 다시 분류 기록)
    // 같은 사건 묶음 렌더 확인 기사 제목 (#163)
    private static final String RENDER_STORY_TITLE = "렌더 확인 같은 사건 보도";
    private static final String RENDER_FAILURE_REASON = "render failure reason";
    private static final String RENDER_RECLASSIFY_DETAIL = "articles=4242";
    // 보안 논문 렌더 확인 (#193): 논문 외부 id·제목·초록(화면에 나오면 안 됨), 트렌드 주·단락
    private static final String RENDER_PAPER_EXTERNAL_ID = "render-test-paper";
    private static final String RENDER_PAPER_TITLE = "렌더 확인 보안 논문";
    private static final String RENDER_PAPER_ABSTRACT = "render secret abstract text";
    private static final String RENDER_TREND_WEEK = "2020-01-06";
    private static final String RENDER_TREND_SUMMARY = "렌더 확인 트렌드 단락";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private ArticleSummaryUsageBoard articleSummaryUsageBoard;

    private Map<String, Object> originalFailingSourceState;

    @BeforeEach
    void clearAdminListTables() {
        jdbcTemplate.update("delete from notification");
        jdbcTemplate.update("delete from review_item");
        jdbcTemplate.update("delete from ai_call_log");
        jdbcTemplate.update("delete from push_device");
        jdbcTemplate.update("delete from system_config_history where config_key = ?", HISTORY_CONFIG_KEY);
        originalFailingSourceState = jdbcTemplate.queryForMap(
                "select is_enabled, last_status from source where code = ?", FAILING_SOURCE_CODE);
    }

    @AfterEach
    void restoreSharedRows() {
        jdbcTemplate.update("update source set is_enabled = ?, last_status = ? where code = ?",
                originalFailingSourceState.get("is_enabled"), originalFailingSourceState.get("last_status"), FAILING_SOURCE_CODE);
        jdbcTemplate.update("delete from collect_run where error_code = 'RENDER_TEST_FAILURE'");
        jdbcTemplate.update("delete from admin_audit_log where detail = ?", RENDER_RECLASSIFY_DETAIL);
        // 다른 테스트 클래스가 보는 표는 비워 둠 (알림 기록·기기·분류 후보)
        jdbcTemplate.update("delete from notification");
        jdbcTemplate.update("delete from review_item");
        jdbcTemplate.update("delete from push_device");
        jdbcTemplate.update("delete from source_change_check");
        jdbcTemplate.update("delete from paper_trend_week where week_start_date = cast(? as date)", RENDER_TREND_WEEK);
        jdbcTemplate.update("delete from paper where external_id = ?", RENDER_PAPER_EXTERNAL_ID);
    }

    @Test
    void briefingPageShowsTodaySummaryCallsAndThisMonthAiCost() throws Exception {
        // 하루 상한에 닿은 오늘 (#252): 시각(서울 HH:mm)·호출 수·이번 달 비용 카드
        Instant reachedAt = Instant.parse("2026-12-02T20:05:00Z");
        articleSummaryUsageBoard.publish(new ArticleSummaryDailyUsage(LocalDate.of(2026, 12, 3), 1000, 1000, 200,
                reachedAt.minusSeconds(3600), reachedAt, false));
        try {
            getAsAdmin("/admin/briefings").andExpect(status().isOk())
                    .andExpect(content().string(containsString("05:05에 요약 하루 호출 상한")))
                    .andExpect(content().string(containsString("오늘 요약 호출")))
                    .andExpect(content().string(containsString("이번 달 AI 비용")));
        } finally {
            articleSummaryUsageBoard.publish(ArticleSummaryDailyUsage.notStarted());
        }
    }

    @Test
    void rendersEveryPageWithEmptyTables() throws Exception {
        for (String pagePath : listPagePaths(null)) {
            expectAdminPage(pagePath);
        }
        getAsAdmin("/admin/notices").andExpect(content().string(containsString("아직 올린 공지사항이 없어요")));
        getAsAdmin("/admin/alerts").andExpect(content().string(containsString("최근 30일 동안 보낸 긴급 알림이 없어요")));
        getAsAdmin("/admin/alerts?scope=digest").andExpect(content().string(containsString("최근 30일 동안 보낸 아침 요약이 없어요")));
        getAsAdmin("/admin/share-links").andExpect(content().string(containsString("앱에서 열기 누름")));
        getAsAdmin("/admin/alert-level").andExpect(content().string(containsString("확인 전")));
        // 없는 기사·기록 상세: 목록으로 돌아감
        getAsAdmin("/admin/briefings/999999999").andExpect(status().is3xxRedirection());
        getAsAdmin("/admin/alerts/999999999").andExpect(status().is3xxRedirection());
        getAsAdmin("/admin/papers/999999999").andExpect(status().is3xxRedirection());
        getAsAdmin("/admin/ai-calls").andExpect(content().string(containsString("아직 남은 호출 기록이 없어요")));
        getAsAdmin("/admin/settings/" + HISTORY_CONFIG_KEY + "/history")
                .andExpect(content().string(containsString("아직 바꾼 적이 없어요")));
        getAsAdmin("/admin/source-changes").andExpect(content().string(containsString("아직 추적한 적이 없어요")))
                .andExpect(content().string(containsString("아직 바뀐 원문이 없어요")));
    }

    @Test
    void rendersEveryPageWithRows() throws Exception {
        long noticeId = seedRows();
        long failedArticleId = jdbcTemplate.queryForObject("select id from article where summary_failure_reason = ? limit 1",
                Long.class, RENDER_FAILURE_REASON);
        long alertId = jdbcTemplate.queryForObject(
                "select id from notification where kind = 'ALERT' and push_device_id is null order by id limit 1", Long.class);

        // 원문 변경 (#153): 성공한 NVD 추적 1번, 실패한 EPSS 1번, 점수 변경 1건
        jdbcTemplate.update("insert into source_change_check (check_kind, status, window_start, window_end, read_count, "
                + "changed_article_count, refresh_skipped_count, started_at, finished_at) "
                + "values ('NVD_MODIFIED', 'SUCCESS', now() - interval '3 hours', now(), 7676, 12, 5, now(), now())");
        jdbcTemplate.update("insert into source_change_check (check_kind, status, error_code, started_at, finished_at) "
                + "values ('EPSS', 'FAILED', 'EXTERNAL_API_ERROR', now(), now())");
        jdbcTemplate.update("insert into article_change (article_id, change_kind, previous_value, current_value, source_code, "
                + "is_backfill, detected_at) values (?, 'CVSS_SCORE', '9.3', '8.7', 'NVD', false, now())", failedArticleId);

        for (String pagePath : listPagePaths(noticeId)) {
            expectAdminPage(pagePath);
        }
        getAsAdmin("/admin/source-changes").andExpect(content().string(containsString("NVD 수정분")))
                .andExpect(content().string(containsString("EXTERNAL_API_ERROR")))
                .andExpect(content().string(containsString("8.7")))
                .andExpect(content().string(containsString("href=\"/admin/briefings/" + failedArticleId + "\"")));
        getAsAdmin("/admin/briefings").andExpect(content().string(containsString("원문 변경 다시 쓰기 대기")));
        long paperId = seedPaperRows();
        for (String pagePath : List.of("/admin/briefings/" + failedArticleId, "/admin/alerts/" + alertId,
                "/admin/alerts?scope=device", "/admin/alerts?scope=digest", "/admin/papers/" + paperId,
                "/admin/papers?tab=trends&week=" + RENDER_TREND_WEEK)) {
            expectAdminPage(pagePath);
        }
        getAsAdmin("/admin/briefings").andExpect(content().string(containsString(RENDER_FAILURE_REASON)))
                .andExpect(content().string(containsString("href=\"/admin/briefings/" + failedArticleId + "\"")));
        // 실패한 뉴스 기사: 다시 받는 출처가 아니면 다시 요약 버튼 없음, 사유는 보임
        getAsAdmin("/admin/briefings/" + failedArticleId).andExpect(content().string(containsString(RENDER_FAILURE_REASON)))
                .andExpect(content().string(containsString("원문 사실 값")));
        getAsAdmin("/admin/alerts/" + alertId).andExpect(content().string(containsString("묶인 기사 1건")))
                .andExpect(content().string(containsString("7회")));
        getAsAdmin("/admin/alerts?scope=device").andExpect(content().string(containsString("렌더 확인 기기 전용 알림")));
        getAsAdmin("/admin/alerts?scope=digest").andExpect(content().string(containsString("렌더 확인 아침 요약")));
        getAsAdmin("/admin/interests").andExpect(content().string(containsString(RENDER_RECLASSIFY_DETAIL)))
                .andExpect(content().string(containsString("Windows")));
        getAsAdmin("/admin/sources").andExpect(content().string(containsString("지난 글 채우기")));
        // 확인할 일: 켜진 출처의 수집 실패 (대시보드 숫자는 60초 캐시라 출처 상태로 확인)
        getAsAdmin("/admin").andExpect(content().string(containsString("확인할 일")))
                .andExpect(content().string(containsString("마지막 수집이 실패했어요")))
                .andExpect(content().string(containsString("href=\"/admin/notices\"")));
        getAsAdmin("/admin/sources").andExpect(content().string(containsString("RENDER_TEST_FAILURE: render failure")))
                .andExpect(content().string(containsString("role=\"alert\"")));
        getAsAdmin("/admin/notices").andExpect(content().string(containsString("렌더 확인 공지")))
                .andExpect(content().string(containsString("data-label=\"올린 시각\"")));
        getAsAdmin("/admin/notices/" + noticeId + "/edit").andExpect(content().string(containsString("렌더 확인 공지")));
        getAsAdmin("/admin/alerts").andExpect(content().string(containsString("렌더 확인 긴급 알림")))
                .andExpect(content().string(containsString("방해 금지로 보류 중")));
        getAsAdmin("/admin/ai-calls").andExpect(content().string(containsString("render-model")));
        getAsAdmin("/admin/classification?tab=proposals").andExpect(content().string(containsString("렌더 확인 주제")))
                .andExpect(content().string(containsString("렌더 확인 제품")));
        // 검토할 일: 종류 카드(대기 수) + 공통 목록 (#168)
        getAsAdmin("/admin/reviews").andExpect(content().string(containsString("새 주제 후보")))
                .andExpect(content().string(containsString("검색 실패 검색어")));
        getAsAdmin("/admin/reviews/CATALOG_TOPIC").andExpect(content().string(containsString("렌더 확인 주제")))
                .andExpect(content().string(containsString("/admin/reviews/items/")));
        getAsAdmin("/admin/settings/" + HISTORY_CONFIG_KEY + "/history").andExpect(content().string(containsString("렌더 확인 이유")));
        for (String storyPagePath : List.of("/admin/stories", "/admin/stories?tab=proposals", "/admin/stories?tab=stories")) {
            getAsAdmin(storyPagePath).andExpect(content().string(containsString(RENDER_STORY_TITLE)));
        }
        getAsAdmin("/admin/stories?tab=stories").andExpect(content().string(containsString("대표로")));
        // 보안 논문 (#193): 목록·상세·트렌드에 행이 보이고 초록 원문은 어디에도 없음
        getAsAdmin("/admin/papers").andExpect(content().string(containsString(RENDER_PAPER_TITLE)))
                .andExpect(content().string(containsString("href=\"/admin/papers/" + paperId + "\"")))
                .andExpect(content().string(not(containsString(RENDER_PAPER_ABSTRACT))));
        getAsAdmin("/admin/papers/" + paperId).andExpect(content().string(containsString(RENDER_PAPER_TITLE)))
                .andExpect(content().string(containsString("render paper failure")))
                .andExpect(content().string(containsString("다시 요약")))
                .andExpect(content().string(not(containsString(RENDER_PAPER_ABSTRACT))));
        getAsAdmin("/admin/papers?tab=trends&week=" + RENDER_TREND_WEEK)
                .andExpect(content().string(containsString(RENDER_TREND_SUMMARY)))
                .andExpect(content().string(containsString(RENDER_PAPER_TITLE)));
    }

    // 보안 논문 1건(요약 실패, 초록 있음) + 그 논문을 대표로 둔 트렌드 1행, 반환: 논문 id
    private long seedPaperRows() {
        long paperId = jdbcTemplate.queryForObject("insert into paper (source_id, external_id, title_key, title, author_names, "
                + "author_count, venue_name, published_at, collected_at, landing_url, abstract_text, summary_status, "
                + "summary_attempt_count, summary_failure_reason, topic_code) "
                + "select id, ?, 'render-title-key', ?, 'Render Author', 1, 'arXiv', now(), now(), 'https://arxiv.org/abs/0000.00000', "
                + "?, 'FAILED', 3, 'render paper failure', 'AI_SECURITY' from source where code = 'ARXIV_CS_CR' returning id",
                Long.class, RENDER_PAPER_EXTERNAL_ID, RENDER_PAPER_TITLE, RENDER_PAPER_ABSTRACT);
        jdbcTemplate.update("insert into paper_trend_week (week_start_date, topic_code, paper_count, previous_week_count, "
                + "trend_summary, representative_paper_ids, status, generated_at) "
                + "values (cast(? as date), 'AI_SECURITY', 1, 0, ?, ?, 'DRAFT', now())",
                RENDER_TREND_WEEK, RENDER_TREND_SUMMARY, String.valueOf(paperId));
        return paperId;
    }

    // 목록 화면마다 1행 이상: 공지, 긴급 알림(보냄·보류·기기 전용·아침 요약), AI 호출(성공·실패), 알림 기기·관심 기술, 설정 이력, 수집 실패 출처, 요약 실패 기사(사유), 다시 분류 기록
    private long seedRows() {
        // @Import 로 테스트 컨텍스트를 하나 더 만들지 않게 직접 생성 (DB 연결 수 한도)
        Article article = new ArticleTestWriter(articleRepository, sourceRepository).saveNews(Instant.now(), "GENERAL");
        jdbcTemplate.update("update article set summary_status = 'FAILED', summary_failure_reason = ? where id = ?",
                RENDER_FAILURE_REASON, article.getId());
        // 분류 후보: 대기 1개(근거 기사 1건) + 무시 1개
        jdbcTemplate.update("insert into review_item (kind_code, target_key, display_name, origin, status, resolution_action, "
                + "evidence_count, first_seen_at, last_seen_at, resolved_at) "
                + "values ('CATALOG_TOPIC', '렌더확인주제', '렌더 확인 주제', 'AI', 'PENDING', null, 1, now(), now(), null), "
                + "('CATALOG_PRODUCT', '렌더확인제품', '렌더 확인 제품', 'SUBJECT', 'IGNORED', 'ignore', 1, now(), now(), now())");
        jdbcTemplate.update("insert into review_item_evidence (item_id, evidence_key, article_id, first_seen_at, last_seen_at) "
                + "select id, 'article:' || ?, ?, now(), now() from review_item", article.getId(), article.getId());
        // 같은 사건 묶음 (#163): 자동 묶음 1개(기사 2건) + 대기 후보 1개 + 무시한 후보 1개 (공통 검토 큐 STORY_PAIR)
        Article storyArticle = new ArticleTestWriter(articleRepository, sourceRepository).saveNews(Instant.now(), "GENERAL");
        jdbcTemplate.update("update article set title = ? where id = ?", RENDER_STORY_TITLE, storyArticle.getId());
        long storyId = jdbcTemplate.queryForObject("insert into article_story (lead_article_id, article_count, first_published_at, "
                + "last_published_at) values (?, 2, now(), now()) returning id", Long.class, article.getId());
        jdbcTemplate.update("insert into article_story_member (article_id, story_id, match_reason, match_score, joined_by, joined_at) "
                + "values (?, ?, 'FIRST', 0.850, 'AUTO', now()), (?, ?, 'SAME_SUBJECT', 0.850, 'AUTO', now())",
                article.getId(), storyId, storyArticle.getId(), storyId);
        jdbcTemplate.update("insert into review_item (kind_code, target_key, display_name, origin, status, resolution_action, "
                + "evidence_count, first_seen_at, last_seen_at, resolved_at) "
                + "values ('STORY_PAIR', '1:2', ?, 'SIMILAR_TITLE:0.780', 'PENDING', null, 2, now(), now(), null), "
                + "('STORY_PAIR', '3:4', ?, 'SAME_SUBJECT:0.720', 'IGNORED', 'ignore', 2, now(), now(), now())",
                RENDER_STORY_TITLE, RENDER_STORY_TITLE);
        jdbcTemplate.update("insert into notification (kind, title, body, link_url, is_pinned, pushed_at) "
                + "values ('NOTICE', '렌더 확인 공지', '줄 1\n줄 2', 'https://example.test', true, now())");
        jdbcTemplate.update("insert into notification (kind, alert_category, title, body, pushed_at, open_count) "
                + "values ('ALERT', 'KEV', '렌더 확인 긴급 알림', '본문', now(), 7)");
        jdbcTemplate.update("insert into notification (kind, alert_category, title, body, pushed_at) "
                + "values ('ALERT', 'KISA_URGENT', '렌더 확인 긴급 알림 보류', '본문', null)");
        jdbcTemplate.update("insert into notification_article (notification_id, position, article_id, alert_category) "
                + "select id, 0, ?, alert_category from notification where kind = 'ALERT' and push_device_id is null", article.getId());
        jdbcTemplate.update("insert into ai_call_log (call_type, provider, model, key_label, is_success, failure_reason, "
                + "latency_ms, input_tokens, output_tokens, estimated_cost_usd) values "
                + "('SUMMARY', 'anthropic', 'render-model', 'render', true, null, 1200, 100, 50, 0.0001), "
                + "('TITLE_ANALYSIS', 'anthropic', 'render-model', 'render', false, 'RATE_LIMITED', 300, null, null, null)");
        Long pushDeviceId = jdbcTemplate.queryForObject("insert into push_device (push_token, platform, created_at, updated_at, "
                + "is_quiet_hours_enabled) values ('ExponentPushToken[render-test]', 'ANDROID', now(), now(), true) returning id",
                Long.class);
        jdbcTemplate.update("insert into push_device_interest (push_device_id, kind, code) values (?, 'PRODUCT', 'windows')",
                pushDeviceId);
        // 기기 전용 기록 2종 (기기 전용 알림, 아침 요약)
        jdbcTemplate.update("insert into notification (kind, alert_category, title, body, pushed_at, push_device_id) "
                + "values ('ALERT', 'INTEREST', '렌더 확인 기기 전용 알림', '본문', now(), ?), "
                + "('DIGEST', null, '렌더 확인 아침 요약', '본문', now(), ?)", pushDeviceId, pushDeviceId);
        jdbcTemplate.update("insert into admin_audit_log (admin_username, action, target_type, target_id, detail) "
                + "values (?, 'CATALOG_RECLASSIFY', 'CATALOG_TAG', 'ALL', ?)", ADMIN_USERNAME, RENDER_RECLASSIFY_DETAIL);
        jdbcTemplate.update("insert into system_config_history (config_key, old_value, new_value, changed_by, reason) "
                + "values (?, '300', '200', ?, '렌더 확인 이유')", HISTORY_CONFIG_KEY, ADMIN_USERNAME);
        jdbcTemplate.update("update source set is_enabled = true, last_status = 'FAILED' where code = ?", FAILING_SOURCE_CODE);
        jdbcTemplate.update("insert into collect_run (source_id, started_at, finished_at, status, new_count, error_code, error_message) "
                + "select id, now(), now(), 'FAILED', 0, 'RENDER_TEST_FAILURE', 'render failure' from source where code = ?",
                FAILING_SOURCE_CODE);
        return jdbcTemplate.queryForObject("select id from notification where kind = 'NOTICE'", Long.class);
    }

    // 로그인 뒤 화면 전체 (공지 고치기는 공지가 있을 때만)
    private static List<String> listPagePaths(Long noticeId) {
        List<String> pagePaths = new ArrayList<>(List.of("/admin", "/admin/sources", "/admin/notices", "/admin/alerts",
                "/admin/settings", "/admin/settings/" + HISTORY_CONFIG_KEY + "/history", "/admin/ai-keys", "/admin/ai-calls",
                "/admin/audit", "/admin/password", "/admin/catalog-tags", "/admin/catalog-tags?kind=PRODUCT",
                "/admin/briefings", "/admin/interests", "/admin/share-links", "/admin/alert-level", "/admin/notices/new",
                "/admin/classification", "/admin/classification?tab=proposals", "/admin/classification?tab=proposals&kind=PRODUCT",
                "/admin/classification?tab=topics", "/admin/logs", "/admin/logs?tab=errors", "/admin/source-changes",
                "/admin/reviews", "/admin/reviews/SEARCH_MISS", "/admin/reviews/CATALOG_TOPIC", "/admin/search-queries",
                "/admin/search-queries?days=30", "/admin/stories", "/admin/stories?tab=proposals", "/admin/stories?tab=stories",
                "/admin/stories?tab=stories&page=1",
                "/admin/health", "/admin/sources/KISA/health", "/admin/sources?kind=PAPER", "/admin/sources?kind=ARTICLE",
                "/admin/papers", "/admin/papers?tab=trends", "/admin/papers?tab=topics", "/admin/papers?tab=sources",
                "/admin/papers?tab=papers&status=FAILED&visibility=visible&topic=AI_SECURITY&query=render_x&page=2"));
        if (noticeId != null) {
            pagePaths.add("/admin/notices/" + noticeId + "/edit");
        }
        return pagePaths;
    }

    // 공통: 200, 틀(사이드바·본문 건너뛰기), 사이드바 메뉴 전체 (병합 때 빠지지 않게), 화면 제목 h1
    private void expectAdminPage(String pagePath) throws Exception {
        ResultActions pageResult = getAsAdmin(pagePath).andExpect(status().isOk())
                .andExpect(content().string(containsString("본문으로 건너뛰기")))
                .andExpect(content().string(containsString("id=\"adminMainContent\"")))
                .andExpect(content().string(containsString("<h1 class=\"text-2xl font-bold\">")));
        for (String menuPath : SIDEBAR_MENU_PATHS) {
            pageResult.andExpect(content().string(containsString("href=\"" + menuPath + "\"")));
        }
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(ADMIN_USERNAME).roles("ADMIN")));
    }
}
