package kr.suhsaechan.secbrief.application.notification;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.member.account.AccountAlertLog;

/**
 * 계정 1곳의 오늘 알림 상한 (#477): 오늘 보낸 기록 > 보냄, 다음 날 묶음, 안 보냄 중 하나
 */
final class AccountAlertDailyQuota {

    static final ZoneId ALERT_DAY_ZONE = ZoneId.of("Asia/Seoul");
    // 다음 날 묶음 기록의 종류 (하루 1번 판정에 씀)
    static final String OVERFLOW_DIGEST_KIND = "OVERFLOW_DIGEST";

    enum Decision { PUSH, OVERFLOW, SKIP }

    private final int dailyLimit;
    private final List<AccountAlertLog> pushedToday;
    // 어제 넘친 것이 아직 묶음으로 안 나감 > 일반 알림은 한 자리를 남김 (합계는 상한 그대로, 상한 1 이면 묶음만)
    private final boolean isDigestPending;

    AccountAlertDailyQuota(int dailyLimit, List<AccountAlertLog> pushedToday, boolean isDigestPending) {
        this.dailyLimit = dailyLimit;
        this.pushedToday = new ArrayList<>(pushedToday);
        this.isDigestPending = isDigestPending;
    }

    static LocalDate toAlertDate(Instant now) {
        return LocalDate.ofInstant(now, ALERT_DAY_ZONE);
    }

    /** 같은 대상은 하루 1통, '실제 악용 확인'은 1통 더. 어느 쪽이든 하루 상한 안에서 */
    Decision decide(String kind, String subject, boolean isExploitConfirmed) {
        List<AccountAlertLog> sameSubject = pushedToday.stream()
                .filter(log -> log.kind().equals(kind) && log.subject().equals(subject))
                .toList();
        // 오늘 이미 알린 대상: 처음 '악용 확인'으로 바뀐 것만 남김
        boolean isAlreadyTold = !sameSubject.isEmpty()
                && (!isExploitConfirmed || sameSubject.stream().anyMatch(AccountAlertLog::isExploitConfirmed));
        if (isAlreadyTold) {
            return Decision.SKIP;
        }
        return hasRoom() ? Decision.PUSH : Decision.OVERFLOW;
    }

    /** 일반 알림 자리 */
    private boolean hasRoom() {
        int reservedForDigest = isDigestPending && !hasOverflowDigest() ? 1 : 0;
        return pushedToday.size() < dailyLimit - reservedForDigest;
    }

    boolean hasRoomForDigest() {
        return pushedToday.size() < dailyLimit;
    }

    boolean hasOverflowDigest() {
        return pushedToday.stream().anyMatch(log -> log.kind().equals(OVERFLOW_DIGEST_KIND));
    }
}
