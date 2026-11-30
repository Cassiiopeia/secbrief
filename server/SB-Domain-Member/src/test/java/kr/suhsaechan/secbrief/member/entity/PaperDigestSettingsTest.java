package kr.suhsaechan.secbrief.member.entity;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import kr.suhsaechan.secbrief.member.constant.PaperDigestCadence;
import org.junit.jupiter.api.Test;

/**
 * 논문 묶음 주기 판정 (#193): 꺼짐은 안 보냄, 이번 주 받을 요일·시각 전 안 보냄, 지나면 보냄, 같은 주 두 번 안 보냄, 기기 시간대 기준
 */
class PaperDigestSettingsTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    // 2026-11-30 은 월요일
    private static final Instant MONDAY_0830_SEOUL = Instant.parse("2026-11-29T23:30:00Z");
    private static final Instant MONDAY_0930_SEOUL = Instant.parse("2026-11-30T00:30:00Z");
    private static final Instant WEDNESDAY_SEOUL = Instant.parse("2026-12-02T03:00:00Z");

    @Test
    void sendsOnceAfterDeliveryTimeInDeviceZone() {
        PaperDigestSettings settings = new PaperDigestSettings(PaperDigestCadence.WEEKLY, DayOfWeek.MONDAY, LocalTime.of(9, 0));

        assertThat(settings.isDueAt(MONDAY_0830_SEOUL, SEOUL)).isFalse();
        assertThat(settings.isDueAt(MONDAY_0930_SEOUL, SEOUL)).isTrue();
        settings.markSent(MONDAY_0930_SEOUL, SEOUL);
        assertThat(settings.isDueAt(WEDNESDAY_SEOUL, SEOUL)).isFalse();
        assertThat(settings.isDueAt(MONDAY_0930_SEOUL.plusSeconds(7 * 24 * 3600), SEOUL)).isTrue();
    }

    @Test
    void waitsUntilChosenWeekdayAndNeverSendsWhenOff() {
        PaperDigestSettings fridaySettings = new PaperDigestSettings(PaperDigestCadence.WEEKLY, DayOfWeek.FRIDAY, LocalTime.of(9, 0));

        assertThat(fridaySettings.isDueAt(WEDNESDAY_SEOUL, SEOUL)).isFalse();
        assertThat(PaperDigestSettings.disabledByDefault().isDueAt(WEDNESDAY_SEOUL, SEOUL)).isFalse();
        assertThat(PaperDigestSettings.disabledByDefault().isEnabled()).isFalse();
    }

    @Test
    void keepsLastSentWeekWhenScheduleChanges() {
        PaperDigestSettings settings = new PaperDigestSettings(PaperDigestCadence.WEEKLY, DayOfWeek.MONDAY, LocalTime.of(9, 0));
        settings.markSent(MONDAY_0930_SEOUL, SEOUL);

        PaperDigestSettings changedSettings = settings.withSchedule(PaperDigestCadence.WEEKLY, DayOfWeek.MONDAY, LocalTime.of(8, 0));

        assertThat(changedSettings.isDueAt(WEDNESDAY_SEOUL, SEOUL)).isFalse();
    }
}
