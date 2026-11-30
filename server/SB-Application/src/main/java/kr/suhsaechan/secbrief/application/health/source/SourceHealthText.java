package kr.suhsaechan.secbrief.application.health.source;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;

/**
 * 출처 감시 요약·근거 글 포맷: 건수(소수 1자리), 시간(시간·일), 서울 시각(MM-dd HH:mm)
 */
final class SourceHealthText {

    private static final DateTimeFormatter SEOUL_MINUTE_FORMAT =
            DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(SeoulCalendar.SEOUL);
    private static final int HOURS_PER_DAY = 24;
    // 이 시간 넘으면 일 단위로
    private static final int DAY_DISPLAY_FROM_HOURS = 48;

    private SourceHealthText() {
    }

    static String toCountText(double count) {
        return String.format("%.1f", count);
    }

    static String toPercentText(double ratio) {
        return Math.round(ratio * 100) + "%";
    }

    static String toDurationText(Duration duration) {
        long hours = duration.toHours();
        if (hours >= DAY_DISPLAY_FROM_HOURS) {
            return (hours / HOURS_PER_DAY) + "일";
        }
        return hours >= 1 ? hours + "시간" : duration.toMinutes() + "분";
    }

    static String toSeoulTimeText(Instant instant) {
        return instant == null ? "없음" : SEOUL_MINUTE_FORMAT.format(instant);
    }
}
