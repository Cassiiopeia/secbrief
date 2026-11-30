package kr.suhsaechan.secbrief.member.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import kr.suhsaechan.secbrief.member.constant.PaperDigestCadence;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 기기 1대의 논문 묶음 알림 설정 (#193): 주기(기본 꺼짐), 받을 요일·시각(기기 시간대), 마지막으로 보낸 주
 * 구독 분야는 PushDevice.paperTopicCodes (비어 있으면 모든 분야)
 */
@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PaperDigestSettings {

    public static final DayOfWeek DEFAULT_DAY_OF_WEEK = DayOfWeek.MONDAY;
    public static final LocalTime DEFAULT_DELIVERY_TIME = LocalTime.of(9, 0);

    @Enumerated(EnumType.STRING)
    @Column(name = "paper_digest_cadence", nullable = false, length = 16)
    private PaperDigestCadence cadence = PaperDigestCadence.OFF;

    // ISO 요일 (1 월요일 ~ 7 일요일)
    @Column(name = "paper_digest_day_of_week", nullable = false)
    private int dayOfWeekValue = DEFAULT_DAY_OF_WEEK.getValue();

    @Column(name = "paper_digest_time", nullable = false)
    private LocalTime deliveryTime = DEFAULT_DELIVERY_TIME;

    // 마지막으로 보낸 주의 월요일 (기기 날짜, 주 1번)
    @Column(name = "last_paper_digest_week_start")
    private LocalDate lastSentWeekStartDate;

    public PaperDigestSettings(PaperDigestCadence cadence, DayOfWeek dayOfWeek, LocalTime deliveryTime) {
        this.cadence = cadence;
        this.dayOfWeekValue = dayOfWeek.getValue();
        this.deliveryTime = deliveryTime;
    }

    public static PaperDigestSettings disabledByDefault() {
        return new PaperDigestSettings(PaperDigestCadence.OFF, DEFAULT_DAY_OF_WEEK, DEFAULT_DELIVERY_TIME);
    }

    public DayOfWeek getDayOfWeek() {
        return DayOfWeek.of(dayOfWeekValue);
    }

    public boolean isEnabled() {
        return cadence != PaperDigestCadence.OFF;
    }

    /** 주기·요일·시각 교체 (마지막으로 보낸 주는 유지: 같은 주에 두 번 보내지 않게) */
    public PaperDigestSettings withSchedule(PaperDigestCadence cadence, DayOfWeek dayOfWeek, LocalTime deliveryTime) {
        PaperDigestSettings changedSettings = new PaperDigestSettings(cadence, dayOfWeek, deliveryTime);
        changedSettings.lastSentWeekStartDate = lastSentWeekStartDate;
        return changedSettings;
    }

    /** 보낼 때인지 (주간): 켜짐 + 이번 주 아직 안 보냄 + 기기 시각이 이번 주 받을 요일·시각을 지남 */
    public boolean isDueAt(Instant now, ZoneId deviceZone) {
        if (cadence != PaperDigestCadence.WEEKLY) {
            return false;
        }
        ZonedDateTime deviceNow = now.atZone(deviceZone);
        LocalDate weekStartDate = toWeekStartDate(deviceNow.toLocalDate());
        if (weekStartDate.equals(lastSentWeekStartDate)) {
            return false;
        }
        ZonedDateTime dueAt = weekStartDate.with(TemporalAdjusters.nextOrSame(getDayOfWeek())).atTime(deliveryTime)
                .atZone(deviceZone);
        return !deviceNow.isBefore(dueAt);
    }

    /** 보냄 표시 (기기 날짜 기준 이번 주 월요일) */
    public void markSent(Instant now, ZoneId deviceZone) {
        this.lastSentWeekStartDate = toWeekStartDate(now.atZone(deviceZone).toLocalDate());
    }

    private static LocalDate toWeekStartDate(LocalDate deviceDate) {
        return deviceDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
