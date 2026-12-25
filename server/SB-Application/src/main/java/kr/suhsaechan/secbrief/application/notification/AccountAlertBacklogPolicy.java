package kr.suhsaechan.secbrief.application.notification;

import java.time.Duration;
import java.time.Instant;

/**
 * 계정 구독 알림(CVE 변경, 따라간 사안)의 밀린 분량 기한: 7일 (사안 묶음 기간과 같음)
 */
final class AccountAlertBacklogPolicy {

    private static final Duration MAXIMUM_BACKLOG_AGE = Duration.ofDays(7);

    private AccountAlertBacklogPolicy() {
    }

    static Instant toOldestAlertableTime(Instant now) {
        return now.minus(MAXIMUM_BACKLOG_AGE);
    }
}
