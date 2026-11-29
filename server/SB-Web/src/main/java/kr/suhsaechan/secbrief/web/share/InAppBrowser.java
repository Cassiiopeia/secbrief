package kr.suhsaechan.secbrief.web.share;

import java.util.Arrays;
import java.util.List;

/**
 * 공유 링크를 여는 앱 안 브라우저 5종 + 없음: User-Agent 낱말로 판별
 * 앱 안 브라우저는 유니버설 링크·앱 링크가 동작하지 않아 페이지가 앱 열기를 대신 시도함
 */
public enum InAppBrowser {
    // 카카오톡: "KAKAOTALK 10.4.5"
    KAKAOTALK(List.of("KAKAOTALK")),
    // 인스타그램: "Instagram 312.0.0..."
    INSTAGRAM(List.of("Instagram")),
    // 페이스북·메신저: FBAN(iOS 앱 이름), FBAV(앱 버전), FB_IAB(Android 앱 안 브라우저)
    FACEBOOK(List.of("FBAN/", "FBAV/", "FB_IAB")),
    // 라인: " Line/13.1.0"
    LINE(List.of(" Line/")),
    // 네이버 앱: "NAVER(inapp; search; ...)"
    NAVER(List.of("NAVER(inapp")),
    NONE(List.of());

    // 낱말 중 하나라도 있으면 그 브라우저 (대소문자 구분: Line 을 다른 낱말과 헷갈리지 않게)
    private final List<String> userAgentTokens;

    InAppBrowser(List<String> userAgentTokens) {
        this.userAgentTokens = userAgentTokens;
    }

    /** User-Agent > 앱 안 브라우저 (모르면 NONE) */
    public static InAppBrowser fromUserAgent(String userAgent) {
        if (userAgent == null) {
            return NONE;
        }
        return Arrays.stream(values())
                .filter(inAppBrowser -> inAppBrowser.userAgentTokens.stream().anyMatch(userAgent::contains))
                .findFirst()
                .orElse(NONE);
    }
}
