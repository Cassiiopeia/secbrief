package kr.suhsaechan.secbrief.web.share;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

/**
 * 방문자 판별 (User-Agent > 기기·앱 안 브라우저·자동 시도 여부), 예시 UA 는 각 앱이 보내는 모양 그대로
 */
class ShareVisitorTest {

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "카카오톡 Android | Mozilla/5.0 (Linux; Android 14; SM-S918N; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0 Mobile Safari/537.36;KAKAOTALK 2610450 | ANDROID | KAKAOTALK | true",
            "카카오톡 iOS | Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 KAKAOTALK 10.9.5 | IOS | KAKAOTALK | true",
            "인스타그램 iOS | Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 Instagram 357.0.0.25.101 (iPhone15,2; iOS 18_1; ko_KR) | IOS | INSTAGRAM | true",
            "페이스북 iOS | Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 [FBAN/FBIOS;FBAV/490.0.0.40.108;FBBV/123] | IOS | FACEBOOK | true",
            "페이스북 Android | Mozilla/5.0 (Linux; Android 14; Pixel 8; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0 Mobile Safari/537.36 [FB_IAB/FB4A;FBAV/490.0.0.40.108;] | ANDROID | FACEBOOK | true",
            "라인 iOS | Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 Safari Line/14.19.0 | IOS | LINE | true",
            "네이버 iOS | Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Mobile/15E148 NAVER(inapp; search; 2000; 12.10.1; 15PRO) | IOS | NAVER | true",
            "iOS Safari | Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1 | IOS | NONE | false",
            "Android 크롬 | Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36 | ANDROID | NONE | true",
            "데스크톱 크롬 | Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 | DESKTOP | NONE | false",
            "카카오톡 PC | Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36 KAKAOTALK | DESKTOP | KAKAOTALK | false",
    })
    void resolvesPlatformInAppBrowserAndAutoOpen(String caseName, String userAgent, ShareVisitorPlatform expectedPlatform,
                                                 InAppBrowser expectedInAppBrowser, boolean isAutoOpenExpected) {
        ShareVisitor visitor = ShareVisitor.fromUserAgent(userAgent);

        assertThat(visitor.platform()).isEqualTo(expectedPlatform);
        assertThat(visitor.inAppBrowser()).isEqualTo(expectedInAppBrowser);
        assertThat(visitor.shouldTryAutoOpen()).isEqualTo(isAutoOpenExpected);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void treatsMissingUserAgentAsDesktop(String userAgent) {
        ShareVisitor visitor = ShareVisitor.fromUserAgent(userAgent);

        assertThat(visitor.isDesktop()).isTrue();
        assertThat(visitor.isInAppBrowser()).isFalse();
        assertThat(visitor.shouldTryAutoOpen()).isFalse();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Mozilla/5.0 (Linux; Android 14) Chrome/131.0 Mobile | intent://articles/1",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) Mobile/15E148 | secbrief://articles/1",
    })
    void picksAppOpenUrlByPlatform(String userAgent, String expectedAppOpenUrl) {
        assertThat(ShareVisitor.fromUserAgent(userAgent).toAppOpenUrl("secbrief://articles/1", "intent://articles/1"))
                .isEqualTo(expectedAppOpenUrl);
    }
}
