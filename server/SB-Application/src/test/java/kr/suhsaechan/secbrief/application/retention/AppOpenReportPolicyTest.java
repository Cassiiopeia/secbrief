package kr.suhsaechan.secbrief.application.retention;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 앱 열림 보고 검사: 첫 실행 날짜 2020-01-01 ~ 오늘, 플랫폼 3개 (틀리면 세지 않음)
 */
class AppOpenReportPolicyTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    @Test
    void countsValidReportAsTodayCohortRow() {
        assertThat(AppOpenReportPolicy.toCountedAppOpen(new AppOpenRequest("2026-11-20", "ios"), TODAY))
                .contains(new AppOpenReportPolicy.CountedAppOpen(TODAY, LocalDate.of(2026, 11, 20), ClientPlatform.IOS));
        assertThat(AppOpenReportPolicy.toCountedAppOpen(new AppOpenRequest("2026-12-01", "WEB"), TODAY)).isPresent();
        assertThat(AppOpenReportPolicy.toCountedAppOpen(new AppOpenRequest("2020-01-01", "ANDROID"), TODAY)).isPresent();
    }

    @ParameterizedTest
    @CsvSource({"2026-12-02, IOS", "2019-12-31, IOS", "2026-13-01, IOS", "yesterday, IOS", "2026-11-20, WINDOWS",
            "2026-11-20, ''"})
    void ignoresFutureOldMalformedDatesAndUnknownPlatforms(String firstOpenedOn, String platform) {
        assertThat(AppOpenReportPolicy.toCountedAppOpen(new AppOpenRequest(firstOpenedOn, platform), TODAY)).isEmpty();
    }

    @Test
    void ignoresMissingValues() {
        assertThat(AppOpenReportPolicy.toCountedAppOpen(null, TODAY)).isEmpty();
        assertThat(AppOpenReportPolicy.toCountedAppOpen(new AppOpenRequest(null, "IOS"), TODAY)).isEmpty();
        assertThat(AppOpenReportPolicy.toCountedAppOpen(new AppOpenRequest("2026-11-20", null), TODAY)).isEmpty();
    }
}
