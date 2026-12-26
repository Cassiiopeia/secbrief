package kr.suhsaechan.secbrief.application.operatoralert;

import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;

/**
 * 운영자 알림 시점: 심각은 처음 감지(심각으로 오름 포함)면 밤에도 바로, 주의의 처음 감지는 낮(09~22시)에만 바로
 * 밤에 미룬 것, 이어지는 이상, 회복은 09시 이후 하루 1통
 * 따로 보낸 표시를 두지 않고 감지 기록의 시각으로 판정: 보내기에 실패하면 시각이 안 바뀌어 다음 판정에서 다시 담김
 */
final class OperatorAlertSchedule {

    // 하루 묶음을 보내기 시작하는 시각 (서울 0시부터 9시간 뒤)
    private static final Duration DIGEST_TIME_OF_DAY = Duration.ofHours(9);

    // 밤 시작 (서울 22시, 이때부터 다음 날 09시까지는 심각만 보냄)
    private static final Duration NIGHT_START_TIME_OF_DAY = Duration.ofHours(22);

    private OperatorAlertSchedule() {
    }

    /** 처음 알림이거나, 오늘 전에 알린 이상이 이어지고 묶음 시각이 지남 */
    static boolean isAlertDue(HealthIncident incident, Instant now) {
        if (incident.getLastNotifiedAt() == null) {
            return incident.getSeverity() == HealthSeverity.CRITICAL || isDaytime(now);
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

    /** 지난밤(어제 22시 ~ 오늘 09시)의 시작 */
    static Instant toLastNightStart(Instant now) {
        return SeoulCalendar.startOfToday(now).minus(Duration.ofDays(1)).plus(NIGHT_START_TIME_OF_DAY);
    }

    static Instant toDigestTime(Instant now) {
        return SeoulCalendar.startOfToday(now).plus(DIGEST_TIME_OF_DAY);
    }
}
