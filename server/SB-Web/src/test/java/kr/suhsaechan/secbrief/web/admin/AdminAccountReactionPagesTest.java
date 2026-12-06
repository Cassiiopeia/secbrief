package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.admin.account.AdminAccountFeatureStatus;
import kr.suhsaechan.secbrief.application.admin.account.AdminAppAccountService;
import kr.suhsaechan.secbrief.application.admin.account.AdminRecentAccountRow;
import kr.suhsaechan.secbrief.application.admin.follow.AdminFollowService;
import kr.suhsaechan.secbrief.application.admin.follow.AdminFollowedStoryRow;
import kr.suhsaechan.secbrief.application.admin.follow.AdminPeriodCountRow;
import kr.suhsaechan.secbrief.web.support.AdminTestAccounts;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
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
 * 관리자 계정·반응 보강 (#317, DB): 기능 상태, 최근 가입 계정(식별값 없음), 관심 있어요 지표, 로그인 안내 전환표
 * 화면은 비었을 때와 데이터가 있을 때 모두 렌더
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminAccountReactionPagesTest extends PostgresContainerTestSupport {

    private static final String ADMIN_USERNAME = AdminTestAccounts.randomUsername();
    // 화면에 나오면 안 되는 값 (Firebase uid 모양)
    private static final String SECRET_FIREBASE_UID_PREFIX = "secret-firebase-uid-";
    private static final String FOLLOWED_STORY_ALERT_KIND = "FOLLOWED_STORY_UPDATE";
    private static final int ACCOUNT_LIST_LIMIT = 50;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private AdminAppAccountService adminAppAccountService;
    @Autowired
    private AdminFollowService adminFollowService;

    @BeforeEach
    void clearAccountTables() {
        jdbcTemplate.update("delete from account");
        jdbcTemplate.update("delete from notification where kind = ?", FOLLOWED_STORY_ALERT_KIND);
        jdbcTemplate.update("delete from api_usage_daily");
    }

    @Test
    void rendersEmptyStates() throws Exception {
        getAsAdmin("/admin/accounts").andExpect(status().isOk())
                .andExpect(content().string(containsString("기능 상태")))
                .andExpect(content().string(containsString("아직 가입한 계정이 없어요")))
                .andExpect(content().string(containsString("/admin/settings")));
        getAsAdmin("/admin/retention").andExpect(status().isOk())
                .andExpect(content().string(containsString("로그인 안내 전환")))
                .andExpect(content().string(containsString("최근 14일 동안 누른 관심 있어요가 없어요")))
                .andExpect(content().string(containsString("아직 관심 있어요를 누른 사안이 없어요")))
                .andExpect(content().string(containsString("집계 없음")));
        assertThat(adminAppAccountService.findRecentAccounts()).isEmpty();
        assertThat(adminFollowService.loadMostFollowedStories()).isEmpty();
        assertThat(adminFollowService.loadDailyFollows()).isEmpty();
        assertThat(adminFollowService.loadFollowedStoryAlertRows())
                .extracting(AdminPeriodCountRow::recent30DaysCount).containsExactly(0L, 0L);
    }

    @Test
    void showsRecentAccountsWithCountsAndNoIdentifiers() throws Exception {
        long firstAccountId = insertAccount("KAKAO", "2026-12-01T00:00:00Z");
        long secondAccountId = insertAccount("GOOGLE", "2026-12-02T00:00:00Z");
        Article article = saveArticle();
        jdbcTemplate.update("insert into account_saved_article (account_id, article_id, saved_at) values (?, ?, now())",
                secondAccountId, article.getId());
        jdbcTemplate.update("insert into article_like (article_id, account_id) values (?, ?)", article.getId(), secondAccountId);
        jdbcTemplate.update("insert into account_read_article (account_id, article_id, read_at) values (?, ?, now()), (?, ?, now())",
                secondAccountId, article.getId(), firstAccountId, article.getId());

        List<AdminRecentAccountRow> recentAccounts = adminAppAccountService.findRecentAccounts();

        assertThat(recentAccounts).extracting(AdminRecentAccountRow::accountId).containsExactly(secondAccountId, firstAccountId);
        AdminRecentAccountRow newest = recentAccounts.get(0);
        assertThat(newest.savedArticleCount()).isEqualTo(1);
        assertThat(newest.likedArticleCount()).isEqualTo(1);
        assertThat(newest.readArticleCount()).isEqualTo(1);
        assertThat(recentAccounts.get(1).savedArticleCount()).isZero();
        getAsAdmin("/admin/accounts").andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/accounts/" + secondAccountId)))
                .andExpect(content().string(not(containsString(SECRET_FIREBASE_UID_PREFIX))));
    }

    @Test
    void limitsRecentAccountsToFiftyNewestFirst() {
        for (int index = 0; index < ACCOUNT_LIST_LIMIT + 2; index++) {
            insertAccount("APPLE", Instant.parse("2026-11-01T00:00:00Z").plusSeconds(index).toString());
        }

        List<AdminRecentAccountRow> recentAccounts = adminAppAccountService.findRecentAccounts();

        assertThat(recentAccounts).hasSize(ACCOUNT_LIST_LIMIT);
        assertThat(recentAccounts).isSortedAccordingTo((left, right) -> right.createdAt().compareTo(left.createdAt()));
    }

    @Test
    void groupsFollowsByStoryAndCountsDailyAndAlerts() throws Exception {
        long firstAccountId = insertAccount("KAKAO", "2026-12-01T00:00:00Z");
        long secondAccountId = insertAccount("GOOGLE", "2026-12-01T00:00:00Z");
        Article storyFirstArticle = saveArticle();
        Article storySecondArticle = saveArticle();
        Article lonelyArticle = saveArticle();
        long storyId = jdbcTemplate.queryForObject("""
                insert into article_story (lead_article_id, article_count, first_published_at, last_published_at)
                values (?, 2, now(), now()) returning id
                """, Long.class, storyFirstArticle.getId());
        jdbcTemplate.update("""
                insert into article_story_member (article_id, story_id, match_reason, match_score, joined_by, joined_at)
                values (?, ?, 'FIRST', 1.000, 'AUTO', now()), (?, ?, 'SAME_CVE', 1.000, 'AUTO', now())
                """, storyFirstArticle.getId(), storyId, storySecondArticle.getId(), storyId);
        // 한 계정이 같은 사안의 기사 둘을 눌러도 1명, 다른 계정까지 사안 2명, 홀로 기사 1명
        follow(firstAccountId, storyFirstArticle.getId());
        follow(firstAccountId, storySecondArticle.getId());
        follow(secondAccountId, storySecondArticle.getId());
        follow(secondAccountId, lonelyArticle.getId());
        jdbcTemplate.update("""
                insert into notification (kind, title, body, open_count, created_at)
                values (?, 't', 'b', 3, now()), (?, 't', 'b', 0, now())
                """, FOLLOWED_STORY_ALERT_KIND, FOLLOWED_STORY_ALERT_KIND);

        List<AdminFollowedStoryRow> storyRows = adminFollowService.loadMostFollowedStories();

        assertThat(storyRows).hasSize(2);
        assertThat(storyRows.get(0).totalFollowerCount()).isEqualTo(2);
        assertThat(storyRows.get(0).recent7DaysFollowerCount()).isEqualTo(2);
        assertThat(storyRows.get(1).representativeArticleId()).isEqualTo(lonelyArticle.getId());
        assertThat(storyRows.get(1).totalFollowerCount()).isEqualTo(1);
        assertThat(adminFollowService.loadDailyFollows()).hasSize(1);
        assertThat(adminFollowService.loadDailyFollows().get(0).count()).isEqualTo(4);
        List<AdminPeriodCountRow> alertRows = adminFollowService.loadFollowedStoryAlertRows();
        assertThat(alertRows.get(0).todayCount()).isEqualTo(2);
        assertThat(alertRows.get(1).recent30DaysCount()).isEqualTo(3);
        getAsAdmin("/admin/retention").andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/briefings/" + lonelyArticle.getId())))
                .andExpect(content().string(containsString("후속 알림 보냄")));
    }

    @Test
    void readsFeatureStatusWithoutValues() {
        AdminAccountFeatureStatus featureStatus = adminAppAccountService.loadFeatureStatus();

        // 기본값: 계정 기능 꺼짐, 후속 알림 꺼짐, 미사용 계정 알림 켜짐
        assertThat(featureStatus.isAccountFeaturesEnabled()).isFalse();
        assertThat(featureStatus.isFollowedStoryAlertEnabled()).isFalse();
        assertThat(featureStatus.isInactiveAccountPushEnabled()).isTrue();
    }

    private long insertAccount(String provider, String createdAt) {
        return jdbcTemplate.queryForObject("""
                insert into account (firebase_uid, provider, created_at) values (?, ?, ?::timestamptz) returning id
                """, Long.class, SECRET_FIREBASE_UID_PREFIX + System.nanoTime(), provider, createdAt);
    }

    private void follow(long accountId, long articleId) {
        jdbcTemplate.update("""
                insert into account_followed_article (account_id, article_id, followed_at, last_checked_at)
                values (?, ?, now(), now())
                """, accountId, articleId);
    }

    private Article saveArticle() {
        return new ArticleTestWriter(articleRepository, sourceRepository)
                .saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).with(user(ADMIN_USERNAME).roles("ADMIN")));
    }
}
