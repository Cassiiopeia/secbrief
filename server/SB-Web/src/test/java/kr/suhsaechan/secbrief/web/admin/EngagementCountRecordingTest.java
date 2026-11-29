package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Date;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopic;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageFlushService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.web.share.SharePaths;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 집계용 최소 이벤트 기록 (DB, #129): 공유 페이지 방문(일반·인앱·봇·없는 기사), 공유 버튼 누름, 알림 누름(기록별 + 일별)
 * 저장은 날짜·묶음·건수와 알림 누름 수뿐 (User-Agent 는 종류 판정에만 쓰고 남기지 않음)
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EngagementCountRecordingTest extends PostgresContainerTestSupport {

    private static final String KAKAOTALK_IN_APP_USER_AGENT =
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 KAKAOTALK 10.8.0";
    private static final String KAKAOTALK_PREVIEW_USER_AGENT = "facebookexternalhit/1.1; kakaotalk-scrap/1.0";
    private static final String ANDROID_BROWSER_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36";
    // 공유 화면이 sendBeacon 에 쓰는 값: 버튼의 data-share-event, 인라인 스크립트의 기록 주소
    private static final Pattern SHARE_EVENT_ATTRIBUTE_PATTERN = Pattern.compile("data-share-event=\"([A-Z_]+)\"");
    private static final Pattern SHARE_EVENT_PATH_PATTERN = Pattern.compile("var shareEventPath = \"([^\"]+)\"");
    private static final String DESKTOP_BROWSER_USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_0) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ApiUsageFlushService apiUsageFlushService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private Clock clock;

    private LocalDate today;

    @BeforeEach
    void flushPendingCounts() {
        today = SeoulCalendar.toSeoulDate(clock.instant());
        apiUsageFlushService.flush();
    }

    @AfterEach
    void clearNotifications() {
        jdbcTemplate.update("delete from notification");
    }

    @Test
    void countsSharePageVisitsByVisitorCategory() throws Exception {
        Article article = new ArticleTestWriter(articleRepository, sourceRepository).saveNews(Instant.now(), ArticleTopic.GENERAL);
        long previousViewCount = countOf(ApiUsageGroup.SHARE_PAGE_VIEW);
        long previousInAppCount = countOf(ApiUsageGroup.SHARE_PAGE_IN_APP_BROWSER);
        long previousBotCount = countOf(ApiUsageGroup.SHARE_PREVIEW_BOT);
        long previousNotFoundCount = countOf(ApiUsageGroup.SHARE_PAGE_NOT_FOUND);

        mockMvc.perform(get("/a/" + article.getId()).header(HttpHeaders.USER_AGENT, DESKTOP_BROWSER_USER_AGENT))
                .andExpect(status().isOk());
        mockMvc.perform(get("/a/" + article.getId()).header(HttpHeaders.USER_AGENT, KAKAOTALK_IN_APP_USER_AGENT))
                .andExpect(status().isOk());
        mockMvc.perform(get("/a/" + article.getId()).header(HttpHeaders.USER_AGENT, KAKAOTALK_PREVIEW_USER_AGENT))
                .andExpect(status().isOk());
        mockMvc.perform(get("/a/999999999")).andExpect(status().isNotFound());
        apiUsageFlushService.flush();

        // 사람 방문 2 (그중 인앱 1), 봇 1, 없는 기사 1
        assertThat(countOf(ApiUsageGroup.SHARE_PAGE_VIEW)).isEqualTo(previousViewCount + 2);
        assertThat(countOf(ApiUsageGroup.SHARE_PAGE_IN_APP_BROWSER)).isEqualTo(previousInAppCount + 1);
        assertThat(countOf(ApiUsageGroup.SHARE_PREVIEW_BOT)).isEqualTo(previousBotCount + 1);
        assertThat(countOf(ApiUsageGroup.SHARE_PAGE_NOT_FOUND)).isEqualTo(previousNotFoundCount + 1);
    }

    @Test
    void countsShareButtonClicksWithoutAuthentication() throws Exception {
        long previousOpenAppCount = countOf(ApiUsageGroup.SHARE_OPEN_APP_CLICK);
        long previousStoreCount = countOf(ApiUsageGroup.SHARE_STORE_CLICK);

        mockMvc.perform(post("/api/v1/share-events").param("type", "OPEN_APP")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/share-events").param("type", "STORE")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/share-events").param("type", "STORE")).andExpect(status().isNoContent());
        // 모르는 값·값 없음: 204, 기록 안 함
        mockMvc.perform(post("/api/v1/share-events").param("type", "UNKNOWN")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/share-events")).andExpect(status().isNoContent());
        apiUsageFlushService.flush();

        assertThat(countOf(ApiUsageGroup.SHARE_OPEN_APP_CLICK)).isEqualTo(previousOpenAppCount + 1);
        assertThat(countOf(ApiUsageGroup.SHARE_STORE_CLICK)).isEqualTo(previousStoreCount + 2);
    }

    // 공유 화면(share-page.html)의 버튼 값·기록 주소 그대로 보내면 집계됨: ?type=OPEN_APP 1번, STORE 2번(App Store·Google Play)
    @Test
    void countsClicksSentWithSharePageButtonValues() throws Exception {
        Article article = new ArticleTestWriter(articleRepository, sourceRepository).saveNews(Instant.now(), ArticleTopic.GENERAL);
        String sharePage = mockMvc.perform(get("/a/" + article.getId()).header(HttpHeaders.USER_AGENT, ANDROID_BROWSER_USER_AGENT))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        Matcher pathMatcher = SHARE_EVENT_PATH_PATTERN.matcher(sharePage);
        assertThat(pathMatcher.find()).as("공유 화면의 기록 주소").isTrue();
        List<String> buttonEventTypes = SHARE_EVENT_ATTRIBUTE_PATTERN.matcher(sharePage).results()
                .map(matchResult -> matchResult.group(1)).toList();
        assertThat(buttonEventTypes).containsExactlyInAnyOrder("OPEN_APP", "STORE", "STORE");
        // 자바스크립트 문자열의 \/ 는 브라우저에서 / (Thymeleaf 인라인 이스케이프)
        String shareEventPath = pathMatcher.group(1).replace("\\/", "/");
        assertThat(shareEventPath).isEqualTo(SharePaths.SHARE_EVENTS);
        long previousOpenAppCount = countOf(ApiUsageGroup.SHARE_OPEN_APP_CLICK);
        long previousStoreCount = countOf(ApiUsageGroup.SHARE_STORE_CLICK);

        for (String buttonEventType : buttonEventTypes) {
            mockMvc.perform(post(shareEventPath + "?type=" + buttonEventType)).andExpect(status().isNoContent());
        }
        apiUsageFlushService.flush();

        assertThat(countOf(ApiUsageGroup.SHARE_OPEN_APP_CLICK)).isEqualTo(previousOpenAppCount + 1);
        assertThat(countOf(ApiUsageGroup.SHARE_STORE_CLICK)).isEqualTo(previousStoreCount + 2);
    }

    @Test
    void countsNotificationOpensPerRecordAndPerDay() throws Exception {
        Long notificationId = jdbcTemplate.queryForObject("insert into notification (kind, alert_category, title, body, pushed_at) "
                + "values ('ALERT', 'KEV', '누름 확인 알림', '본문', now()) returning id", Long.class);
        long previousOpenCount = countOf(ApiUsageGroup.NOTIFICATION_OPEN);
        long previousScreenCount = countOf(ApiUsageGroup.NOTIFICATION);

        mockMvc.perform(post("/api/v1/notifications/" + notificationId + "/opens")).andExpect(status().isNoContent());
        mockMvc.perform(post("/api/v1/notifications/" + notificationId + "/opens")).andExpect(status().isNoContent());
        // 없는 번호: 204, 기록 안 함
        mockMvc.perform(post("/api/v1/notifications/999999999/opens")).andExpect(status().isNoContent());
        apiUsageFlushService.flush();

        assertThat(jdbcTemplate.queryForObject("select open_count from notification where id = ?", Long.class, notificationId))
                .isEqualTo(2);
        assertThat(countOf(ApiUsageGroup.NOTIFICATION_OPEN)).isEqualTo(previousOpenCount + 2);
        // 누름 기록은 알림함 화면 요청이 아님
        assertThat(countOf(ApiUsageGroup.NOTIFICATION)).isEqualTo(previousScreenCount);
    }

    private long countOf(ApiUsageGroup usageGroup) {
        List<Long> requestCounts = jdbcTemplate.queryForList(
                "select request_count from api_usage_daily where usage_date = ? and usage_group = ?",
                Long.class, Date.valueOf(today), usageGroup.name());
        return requestCounts.isEmpty() ? 0 : requestCounts.get(0);
    }
}
