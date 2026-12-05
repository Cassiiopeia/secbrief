package kr.suhsaechan.secbrief.web.notification;

import kr.suhsaechan.secbrief.application.notification.PushTickLock;
import javax.sql.DataSource;
import java.util.concurrent.atomic.AtomicInteger;
import java.sql.Statement;
import java.sql.Connection;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.notification.FollowedStoryAlertService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 관심 사안 후속 알림 (DB, 발송기는 가짜): 꺼져 있으면 안 보냄, 새 기사가 있으면 연결 기기에 1번, 같은 날 다시 안 보냄
 */
@SpringBootTest
@ActiveProfiles("test")
class FollowedStoryAlertTest extends PostgresContainerTestSupport {

    @Autowired
    private FollowedStoryAlertService followedStoryAlertService;
    @Autowired
    private SystemConfigService systemConfigService;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PushTickLock pushTickLock;
    @Autowired
    private DataSource dataSource;
    @MockitoBean
    private PushSender pushSender;

    @Test
    void sendsOneUpdatePerStoryPerDayToLinkedDevices() {
        List<PushMessage> sentMessages = new ArrayList<>();
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> messages = invocation.getArgument(0);
            sentMessages.addAll(messages);
            return messages.stream()
                    .map(message -> PushSendOutcome.accepted(message.pushToken(), "ticket-" + UUID.randomUUID()))
                    .toList();
        });
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        Article followed = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
        Article later = articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false);
        long accountId = insertAccountWithDevice("ExponentPushToken[followed-story]");
        Timestamp anHourAgo = Timestamp.from(Instant.now().minus(1, ChronoUnit.HOURS));
        jdbcTemplate.update("insert into account_followed_article (account_id, article_id, followed_at, last_checked_at) "
                + "values (?, ?, ?, ?)", accountId, followed.getId(), anHourAgo, anHourAgo);
        jdbcTemplate.update("insert into article_cve (article_id, cve_id) values (?, 'CVE-2099-0240'), (?, 'CVE-2099-0240')",
                followed.getId(), later.getId());

        // 전체 스위치 기본 꺼짐
        assertThat(followedStoryAlertService.sendFollowedStoryUpdates()).isZero();
        changeFollowedStoryAlert("true");
        try {
            assertThat(followedStoryAlertService.sendFollowedStoryUpdates()).isEqualTo(1);
            assertThat(followedStoryAlertService.sendFollowedStoryUpdates()).isZero();
        } finally {
            changeFollowedStoryAlert("false");
            jdbcTemplate.update("delete from account where id = ?", accountId);
        }
        assertThat(sentMessages).singleElement().satisfies(message -> assertThat(message.data())
                .containsEntry("notificationKind", "FOLLOWED_STORY_UPDATE")
                .containsEntry("articleId", String.valueOf(later.getId())));
    }

    @Test
    void alertsOnceADayWhenTwoFollowsShareTheSameStory() {
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> messages = invocation.getArgument(0);
            return messages.stream()
                    .map(message -> PushSendOutcome.accepted(message.pushToken(), "ticket-" + UUID.randomUUID()))
                    .toList();
        });
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        List<Article> articles = new ArrayList<>();
        for (int index = 0; index < 3; index++) {
            articles.add(articleTestWriter.saveArticle(Instant.now(), ArticleKind.NEWS, ArticleRegion.DOMESTIC, "GENERAL", false));
        }
        long accountId = insertAccountWithDevice("ExponentPushToken[followed-twice]");
        Timestamp anHourAgo = Timestamp.from(Instant.now().minus(1, ChronoUnit.HOURS));
        // 같은 CVE 의 기사 2건을 각각 따라감, 3번째가 새 기사
        for (Article article : articles) {
            jdbcTemplate.update("insert into article_cve (article_id, cve_id) values (?, 'CVE-2099-0241')", article.getId());
        }
        for (Article followed : articles.subList(0, 2)) {
            jdbcTemplate.update("insert into account_followed_article (account_id, article_id, followed_at, last_checked_at) "
                    + "values (?, ?, ?, ?)", accountId, followed.getId(), anHourAgo, anHourAgo);
        }

        changeFollowedStoryAlert("true");
        try {
            assertThat(followedStoryAlertService.sendFollowedStoryUpdates()).isEqualTo(1);
            // 두 관심 모두 알림 처리
            assertThat(jdbcTemplate.queryForObject("select count(*) from account_followed_article "
                    + "where account_id = ? and last_alerted_at is not null", Integer.class, accountId)).isEqualTo(2);
            assertThat(followedStoryAlertService.sendFollowedStoryUpdates()).isZero();
            // 알린 뒤에 같은 사안을 새로 따라가도 오늘은 알리지 않음
            jdbcTemplate.update("insert into account_followed_article (account_id, article_id, followed_at, last_checked_at) "
                    + "values (?, ?, ?, ?)", accountId, articles.get(2).getId(), anHourAgo, anHourAgo);
            assertThat(followedStoryAlertService.sendFollowedStoryUpdates()).isZero();
        } finally {
            changeFollowedStoryAlert("false");
            jdbcTemplate.update("delete from account where id = ?", accountId);
        }
    }

    @Test
    void runsPushTickOnlyWhenNoOtherServerHoldsTheLock() throws Exception {
        AtomicInteger runCount = new AtomicInteger();
        try (Connection otherServer = dataSource.getConnection()) {
            otherServer.setAutoCommit(false);
            try (Statement statement = otherServer.createStatement()) {
                statement.execute("select pg_advisory_xact_lock(240000001)");
            }
            assertThat(pushTickLock.runIfAcquired(runCount::incrementAndGet)).isFalse();
            otherServer.rollback();
        }
        assertThat(pushTickLock.runIfAcquired(runCount::incrementAndGet)).isTrue();
        assertThat(runCount).hasValue(1);
    }

    private long insertAccountWithDevice(String pushToken) {
        Long accountId = jdbcTemplate.queryForObject(
                "insert into account (firebase_uid, provider) values (?, 'GOOGLE') returning id", Long.class,
                "followed-story-" + UUID.randomUUID());
        jdbcTemplate.update("insert into push_device (push_token, platform, account_id) values (?, 'ANDROID', ?)",
                pushToken, accountId);
        return accountId;
    }

    private void changeFollowedStoryAlert(String value) {
        systemConfigService.update(ConfigKey.FOLLOWED_STORY_ALERT_ENABLED, value, "test", "followed story alert test");
    }
}
