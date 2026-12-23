package kr.suhsaechan.secbrief.member.entity;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 고른 시각에 보내는 알림의 회차 1개: 회차 날짜(기기 시간대), 보낼 수 있는 시각
 * 고른 시각이 방해 금지 안이면 방해 금지가 끝날 때 (자정·주를 넘겨도 같은 회차)
 */
public record ScheduledDelivery(LocalDate date, Instant sendableAt) {

    // 서버가 잠깐 멈춰 놓친 회차를 늦게 보내는 허용 시간 (넘으면 다음 회차)
    public static final Duration MAXIMUM_LATE_SEND_DELAY = Duration.ofHours(1);

    /** 후보 날짜 중 지금 보낼 회차 (방해 금지 중이거나 허용 시간이 지났으면 없음) */
    static Optional<ScheduledDelivery> findDue(List<LocalDate> candidateDates, LocalTime scheduledTime,
                                               QuietHours quietHours, Instant now) {
        if (quietHours.isActiveAt(now)) {
            return Optional.empty();
        }
        ZoneId deviceZone = ZoneId.of(quietHours.getTimeZone());
        return candidateDates.stream()
                .map(date -> new ScheduledDelivery(date, toSendableAt(ZonedDateTime.of(date, scheduledTime, deviceZone),
                        quietHours)))
                .filter(delivery -> !now.isBefore(delivery.sendableAt())
                        && now.isBefore(delivery.sendableAt().plus(MAXIMUM_LATE_SEND_DELAY)))
                .findFirst();
    }

    // 고른 시각 > 방해 금지 안이면 그 뒤 처음 오는 끝 시각 (서머타임에 없는 시각은 ZonedDateTime 이 뒤로 밂)
    private static Instant toSendableAt(ZonedDateTime scheduledAt, QuietHours quietHours) {
        if (!quietHours.isActiveAt(scheduledAt.toInstant())) {
            return scheduledAt.toInstant();
        }
        ZonedDateTime endAt = ZonedDateTime.of(scheduledAt.toLocalDate(), quietHours.getEndTime(), scheduledAt.getZone());
        if (!endAt.isAfter(scheduledAt)) {
            endAt = ZonedDateTime.of(scheduledAt.toLocalDate().plusDays(1), quietHours.getEndTime(), scheduledAt.getZone());
        }
        return endAt.toInstant();
    }
}
