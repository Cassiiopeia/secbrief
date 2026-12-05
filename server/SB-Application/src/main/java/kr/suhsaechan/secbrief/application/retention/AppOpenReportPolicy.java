package kr.suhsaechan.secbrief.application.retention;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;

/**
 * 앱 열림 보고 검사: 첫 실행 날짜(2020-01-01 ~ 오늘), 플랫폼 3개 > 셀 값 (틀리면 빈 값 = 세지 않음)
 */
public final class AppOpenReportPolicy {

    // 앱 출시 전 날짜는 기기 시계 오류로 봄
    static final LocalDate EARLIEST_FIRST_OPENED_ON = LocalDate.of(2020, 1, 1);

    private AppOpenReportPolicy() {
    }

    /** 셀 값 1개: 연 날(서울 오늘), 코호트(첫 실행 날), 플랫폼 */
    public record CountedAppOpen(LocalDate openDate, LocalDate firstOpenedOn, ClientPlatform platform) {
    }

    public static Optional<CountedAppOpen> toCountedAppOpen(AppOpenRequest request, LocalDate seoulToday) {
        if (request == null) {
            return Optional.empty();
        }
        Optional<ClientPlatform> platform = ClientPlatform.fromValue(request.platform());
        Optional<LocalDate> firstOpenedOn = parseDate(request.firstOpenedOn());
        if (platform.isEmpty() || firstOpenedOn.isEmpty()) {
            return Optional.empty();
        }
        boolean isWithinRange = !firstOpenedOn.get().isBefore(EARLIEST_FIRST_OPENED_ON)
                && !firstOpenedOn.get().isAfter(seoulToday);
        return isWithinRange
                ? Optional.of(new CountedAppOpen(seoulToday, firstOpenedOn.get(), platform.get()))
                : Optional.empty();
    }

    private static Optional<LocalDate> parseDate(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(value.strip()));
        } catch (DateTimeParseException exception) {
            return Optional.empty();
        }
    }
}
