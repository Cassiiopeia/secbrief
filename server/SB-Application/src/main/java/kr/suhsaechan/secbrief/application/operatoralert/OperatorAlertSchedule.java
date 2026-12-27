package kr.suhsaechan.secbrief.application.operatoralert;

import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;

/**
 * 운영자 알림 시점: 처음 감지는 낮(09~22시)에 바로, 밤에는 밤에도 알리는 감시(HealthMonitor.isNightAlertTarget)만 바로
 * 밤에 미룬 것, 이어지는 이상, 회복은 09시 이후 하루 1통
 * 감지 기록의 알림 시각·대기 표시(isAlertPending)로 판정: 보내기에 실패하면 안 바뀌어 다음 판정에서 다시 담김
 */
final class OperatorAlertSchedule {

    // 하루 묶음을 보내기 시작하는 시각 (서울 0시부터 9시간 뒤)
    private static final Duration DIGEST_TIME_OF_DAY = Duration.ofHours(9);

    // 밤 시작 (서울 22시, 다음 날 09시까지)
    private static final Duration NIGHT_START_TIME_OF_DAY = Duration.ofHours(22);

    // 알리기 전에 회복한 항목을 담는 기한
    private static final Duration RECOVERED_CARRY_DURATION = Duration.ofDays(7);

    private OperatorAlertSchedule() {
    }

    /** 처음 알림이거나, 오늘 전에 알린 이상이 이어지고 묶음 시각이 지남 */
    static boolean isAlertDue(HealthIncident incident, boolean isNightAlertTarget, Instant now) {
        if (incident.getLastNotifiedAt() == null) {
            return isNightAlertTarget || isDaytime(now);
        }
        return isDaytime(now) && incident.getLastNotifiedAt().isBefore(SeoulCalendar.startOfToday(now));
    }

    /** 묶음 시각 전에 회복한 것만 (그 뒤 회복은 다음 날 묶음) */
    static boolean isRecoveryDue(HealthIncident incident, Instant now) {
        return isDaytime(now) && incident.getResolvedAt().isBefore(toDigestTime(now));
    }

    static boolean isDaytime(Instant now) {
        return !now.isBefore(toDigestTime(now))
                && now.isBefore(SeoulCalendar.startOfToday(now).plus(NIGHT_START_TIME_OF_DAY));
    }

    /** 알리기 전에 회복한 것 중 담을 수 있는 가장 오래된 회복 시각 (알림을 오래 껐다 켜도 길게 나오지 않게) */
    static Instant toOldestCarriedResolvedTime(Instant now) {
        return now.minus(RECOVERED_CARRY_DURATION);
    }

    /** 회복만 한 항목이 혼자서 알림을 만드는지: 오늘 묶음 시각 전에 감지한 것만 (낮의 잠깐 이상은 다음 묶음·다른 알림에 함께) */
    static boolean isDigestCarryOver(HealthIncident incident, Instant now) {
        return incident.getFirstSeenAt().isBefore(toDigestTime(now));
    }

    static Instant toDigestTime(Instant now) {
        return SeoulCalendar.startOfToday(now).plus(DIGEST_TIME_OF_DAY);
    }
}
