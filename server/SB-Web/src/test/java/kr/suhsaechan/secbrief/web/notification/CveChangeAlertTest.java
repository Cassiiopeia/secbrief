package kr.suhsaechan.secbrief.web.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.notification.CveChangeAlertService;
import kr.suhsaechan.secbrief.member.account.AccountCveSubscriptionRepository;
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
 * 구독 CVE 변경 알림 (DB, 발송기는 가짜): 구독 전 변경은 안 보냄, 새 변경이 있으면 연결 기기에 1번, 같은 변경은 다시 안 보냄
 */
@SpringBootTest
@ActiveProfiles("test")
class CveChangeAlertTest extends PostgresContainerTestSupport {

    private static final String CVE_ID = "CVE-2099-0327";

    @Autowired
    private CveChangeAlertService cveChangeAlertService;
    @Autowired
    private AccountCveSubscriptionRepository accountCveSubscriptionRepository;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoBean
    private PushSender pushSender;

    @Test
    void sendsOnlyNewChangesOnceToLinkedDevices() {
        List<PushMessage> sentMessages = new ArrayList<>();
        given(pushSender.isAvailable()).willReturn(true);
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> messages = invocation.getArgument(0);
            sentMessages.addAll(messages);
            return messages.stream()
                    .map(message -> PushSendOutcome.accepted(message.pushToken(), "ticket-" + UUID.randomUUID()))
                    .toList();
        });
        Article article = new ArticleTestWriter(articleRepository, sourceRepository)
                .saveArticle(Instant.now(), ArticleKind.VULNERABILITY, ArticleRegion.OVERSEAS, "GENERAL", false);
        jdbcTemplate.update("update article set cve_id = ? where id = ?", CVE_ID, article.getId());
        long accountId = insertAccountWithDevice("ExponentPushToken[cve-change]");
        insertChange(article.getId(), "CVSS_SCORE", "5.0", "6.0", false);
        accountCveSubscriptionRepository.subscribeIfArticleExists(accountId, CVE_ID, Instant.now());
        try {
            // 구독 전 변경은 알리지 않음
            assertThat(cveChangeAlertService.sendCveChangeAlerts()).isZero();
            // 새 변경: 점수, KEV 등재, (알리지 않는 종류) 브리핑 다시 씀, (알리지 않는 첫 채우기)
            insertChange(article.getId(), "CVSS_SCORE", "7.5", "9.8", false);
            insertChange(article.getId(), "KEV_LISTED", null, null, false);
            insertChange(article.getId(), "BRIEF_REWRITTEN", null, null, false);
            insertChange(article.getId(), "SEVERITY", null, "심각", true);

            assertThat(cveChangeAlertService.sendCveChangeAlerts()).isEqualTo(1);
            assertThat(cveChangeAlertService.sendCveChangeAlerts()).isZero();
            // 알린 뒤 변경만 다시 알림
            insertChange(article.getId(), "WITHDRAWN", null, null, false);
            assertThat(cveChangeAlertService.sendCveChangeAlerts()).isEqualTo(1);
        } finally {
            jdbcTemplate.update("delete from account where id = ?", accountId);
            // 변경 이력이 다른 테스트(관리자 빈 표 화면)에 남지 않게 (기사를 지우면 이력도 함께)
            jdbcTemplate.update("delete from article where id = ?", article.getId());
        }
        assertThat(sentMessages).hasSize(2);
        assertThat(sentMessages.get(0).data()).containsEntry("notificationKind", "CVE_CHANGE")
                .containsEntry("articleId", String.valueOf(article.getId()));
        assertThat(sentMessages.get(0).body()).isEqualTo(CVE_ID + " · 악용 확인 등재 외 1건");
        assertThat(sentMessages.get(1).body()).isEqualTo(CVE_ID + " · 철회");
    }

    @Test
    void doesNotSubscribeToUnknownCveAndKeepsSubscriptionsPerAccount() {
        long accountId = insertAccountWithDevice("ExponentPushToken[cve-unknown]");
        try {
            assertThat(accountCveSubscriptionRepository.existsArticle("CVE-2099-9999")).isFalse();
            accountCveSubscriptionRepository.subscribeIfArticleExists(accountId, "CVE-2099-9999", Instant.now());
            assertThat(accountCveSubscriptionRepository.countByAccountId(accountId)).isZero();
        } finally {
            jdbcTemplate.update("delete from account where id = ?", accountId);
        }
    }

    private void insertChange(long articleId, String changeKind, String previousValue, String currentValue, boolean isBackfill) {
        jdbcTemplate.update("insert into article_change (article_id, change_kind, previous_value, current_value, source_code, "
                + "is_backfill, detected_at) values (?, ?, ?, ?, 'NVD', ?, now())",
                articleId, changeKind, previousValue, currentValue, isBackfill);
    }

    private long insertAccountWithDevice(String pushToken) {
        Long accountId = jdbcTemplate.queryForObject(
                "insert into account (firebase_uid, provider) values (?, 'GOOGLE') returning id", Long.class,
                "cve-change-" + UUID.randomUUID());
        jdbcTemplate.update("insert into push_device (push_token, platform, account_id) values (?, 'ANDROID', ?)",
                pushToken, accountId);
        return accountId;
    }
}
