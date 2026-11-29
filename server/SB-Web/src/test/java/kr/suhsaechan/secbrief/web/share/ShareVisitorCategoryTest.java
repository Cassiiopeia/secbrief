package kr.suhsaechan.secbrief.web.share;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

/**
 * 공유 페이지 방문 집계 종류: 미리보기 봇(카카오 미리보기 포함) > 인앱 브라우저(InAppBrowser 5종) > 일반 브라우저, User-Agent 없음은 일반
 */
class ShareVisitorCategoryTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)|PREVIEW_BOT",
            "Mozilla/5.0 (compatible; kakaotalk-scrap/1.0; +https://devtalk.kakao.com/)|PREVIEW_BOT",
            "Slackbot-LinkExpanding 1.0 (+https://api.slack.com/robots)|PREVIEW_BOT",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 Mobile/15E148 KAKAOTALK 10.8.0|IN_APP_BROWSER",
            "Mozilla/5.0 (Linux; Android 15; SM-S928N Build/AP3A; wv) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36 Instagram 350.0|IN_APP_BROWSER",
            "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 NAVER(inapp; search; 2000; 12.10.1)|IN_APP_BROWSER",
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_0) AppleWebKit/605.1.15 Version/18.0 Safari/605.1.15|BROWSER",
            "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36|BROWSER",
            // 공유 화면 앱 열기와 같은 기준: InAppBrowser 5종 밖 앱 안 브라우저는 일반으로 셈
            "Mozilla/5.0 (Linux; Android 15; wv) AppleWebKit/537.36 Chrome/131.0 Mobile Safari/537.36 everytimeApp|BROWSER"
    })
    void classifiesUserAgent(String userAgent, ShareVisitorCategory expectedCategory) {
        assertThat(ShareVisitorCategory.of(userAgent)).isEqualTo(expectedCategory);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void treatsMissingUserAgentAsBrowser(String userAgent) {
        assertThat(ShareVisitorCategory.of(userAgent)).isEqualTo(ShareVisitorCategory.BROWSER);
    }
}
