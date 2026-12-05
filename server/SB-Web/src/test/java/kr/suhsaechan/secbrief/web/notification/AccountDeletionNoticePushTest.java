package kr.suhsaechan.secbrief.web.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import kr.suhsaechan.secbrief.application.notification.AccountDeletionNoticePushService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.member.push.PushMessage;
import kr.suhsaechan.secbrief.member.push.PushSendOutcome;
import kr.suhsaechan.secbrief.member.push.PushSender;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 계정 정리 예정 푸시 (DB, 발송기는 가짜): 30일 전 구간의 연결 기기만 1번, 계정을 다시 쓰면 초기화, 방해 금지·실패는 다음에 다시
 */
@SpringBootTest
@ActiveProfiles("test")
class AccountDeletionNoticePushTest extends PostgresContainerTestSupport {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final String TOKEN_PREFIX = "ExponentPushToken[deletion-notice-";

    @Autowired
    private AccountDeletionNoticePushService accountDeletionNoticePushService;
    @Autowired
    private SystemConfigService systemConfigService;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @MockitoBean
    private PushSender pushSender;

    private final List<PushMessage> sentMessages = new ArrayList<>();
    private final List<Long> accountIds = new ArrayList<>();

    @BeforeEach
    void acceptEveryPush() {
        given(pushSender.isAvailable()).willReturn(true);
        answerPushesWith(AccountDeletionNoticePushTest::accept);
    }

    @AfterEach
    void deleteTestRows() {
        jdbcTemplate.update("delete from push_device where push_token like ?", TOKEN_PREFIX + "%");
        accountIds.forEach(accountId -> jdbcTemplate.update("delete from account where id = ?", accountId));
    }

    @Test
    void sendsOnceToLinkedDevicesOnlyInsideTheNoticeWindow() {
        Instant dueSeenAt = seenAtDaysBeforeDeletion(20);
        long dueAccountId = insertAccount(dueSeenAt);
        insertDevice("due-phone", dueAccountId);
        insertDevice("due-tablet", dueAccountId);
        insertDevice("too-early", insertAccount(seenAtDaysBeforeDeletion(31)));
        insertDevice("already-expired", insertAccount(seenAtDaysBeforeDeletion(-1)));
        insertDevice("signed-out", null);

        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isEqualTo(2);
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isZero();

        String deletionDate = DateTimeFormatter.ofPattern("yyyy년 M월 d일")
                .format(ZonedDateTime.ofInstant(dueSeenAt, SEOUL).plusYears(2));
        assertThat(sentMessages).extracting(PushMessage::pushToken)
                .containsExactlyInAnyOrder(toToken("due-phone"), toToken("due-tablet"));
        assertThat(sentMessages).allSatisfy(message -> {
            assertThat(message.body()).isEqualTo(deletionDate + " 전에 앱을 열면 계정이 그대로 유지돼요");
            // 알림함·기사 번호 없음 (이전 앱은 targetTab 으로 오늘 탭)
            assertThat(message.data()).containsOnly(entry("notificationKind", "ACCOUNT_DELETION_NOTICE"),
                    entry("targetTab", "today"));
        });
    }

    @Test
    void sendsAgainOnlyAfterTheAccountWasUsedAndBecameInactiveAgain() {
        long accountId = insertAccount(seenAtDaysBeforeDeletion(10));
        insertDevice("returning", accountId);
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isEqualTo(1);

        // 다시 접속 > 대상 아님
        updateLastSeenAt(accountId, Instant.now());
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isZero();

        // 시간이 흘러 다시 정리 30일 전 구간: 지난 안내는 새 마지막 접속보다 이전
        Instant laterSeenAt = seenAtDaysBeforeDeletion(5);
        jdbcTemplate.update("update push_device set account_deletion_pushed_at = ? where account_id = ?",
                Timestamp.from(laterSeenAt.minus(1, ChronoUnit.DAYS)), accountId);
        updateLastSeenAt(accountId, laterSeenAt);
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isEqualTo(1);
    }

    @Test
    void waitsUntilQuietHoursEndAndRetriesFailures() {
        long accountId = insertAccount(seenAtDaysBeforeDeletion(10));
        insertDevice("quiet", accountId);
        // 지금을 감싸는 방해 금지 시간 (서울)
        ZonedDateTime now = ZonedDateTime.now(SEOUL);
        jdbcTemplate.update("update push_device set is_quiet_hours_enabled = true, quiet_hours_start_time = ?::time, "
                        + "quiet_hours_end_time = ?::time, time_zone = 'Asia/Seoul' where account_id = ?",
                now.minusHours(1).toLocalTime().withNano(0).toString(), now.plusHours(1).toLocalTime().withNano(0).toString(),
                accountId);
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isZero();
        assertThat(sentMessages).isEmpty();

        jdbcTemplate.update("update push_device set is_quiet_hours_enabled = false where account_id = ?", accountId);
        answerPushesWith(message -> PushSendOutcome.failed(message.pushToken()));
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isZero();

        answerPushesWith(AccountDeletionNoticePushTest::accept);
        assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isEqualTo(1);
    }

    @Test
    void sendsNothingWhenSwitchedOff() {
        insertDevice("switched-off", insertAccount(seenAtDaysBeforeDeletion(10)));
        changeSwitch("false");
        try {
            assertThat(accountDeletionNoticePushService.sendDeletionNotices()).isZero();
        } finally {
            changeSwitch("true");
        }
        assertThat(sentMessages).isEmpty();
    }

    private void answerPushesWith(Function<PushMessage, PushSendOutcome> toOutcome) {
        given(pushSender.send(anyList())).willAnswer(invocation -> {
            List<PushMessage> messages = invocation.getArgument(0);
            sentMessages.addAll(messages);
            return messages.stream().map(toOutcome).toList();
        });
    }

    private static PushSendOutcome accept(PushMessage message) {
        return PushSendOutcome.accepted(message.pushToken(), "ticket-" + UUID.randomUUID());
    }

    // 정리 예정까지 남은 날 > 마지막 접속 시각
    private static Instant seenAtDaysBeforeDeletion(int daysLeft) {
        return ZonedDateTime.now(SEOUL).plusDays(daysLeft).minusYears(2).toInstant().truncatedTo(ChronoUnit.MILLIS);
    }

    private long insertAccount(Instant lastSeenAt) {
        long accountId = jdbcTemplate.queryForObject("insert into account (firebase_uid, provider, last_seen_at) "
                + "values (?, 'GOOGLE', ?) returning id", Long.class, "deletion-notice-" + UUID.randomUUID(),
                Timestamp.from(lastSeenAt));
        accountIds.add(accountId);
        return accountId;
    }

    private void insertDevice(String name, Long accountId) {
        jdbcTemplate.update("insert into push_device (push_token, platform, account_id) values (?, 'ANDROID', ?)",
                toToken(name), accountId);
    }

    private void updateLastSeenAt(long accountId, Instant lastSeenAt) {
        jdbcTemplate.update("update account set last_seen_at = ? where id = ?", Timestamp.from(lastSeenAt), accountId);
    }

    private void changeSwitch(String value) {
        systemConfigService.update(ConfigKey.INACTIVE_ACCOUNT_PUSH_ENABLED, value, "test", "account deletion notice test");
    }

    private static String toToken(String name) {
        return TOKEN_PREFIX + name + "]";
    }
}
