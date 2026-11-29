package kr.suhsaechan.secbrief.application.health;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 무시 기간 4개 (관리자 화면 선택지): 1시간, 6시간, 1일, 7일
 */
@Getter
@RequiredArgsConstructor
public enum HealthMuteDuration {
    ONE_HOUR(Duration.ofHours(1), "1시간"),
    SIX_HOURS(Duration.ofHours(6), "6시간"),
    ONE_DAY(Duration.ofDays(1), "1일"),
    SEVEN_DAYS(Duration.ofDays(7), "7일");

    private final Duration duration;
    private final String label;

    public static Optional<HealthMuteDuration> fromParameter(String parameter) {
        return Arrays.stream(values()).filter(value -> value.name().equals(parameter)).findFirst();
    }
}
