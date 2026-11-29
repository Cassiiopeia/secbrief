package kr.suhsaechan.secbrief.web.share;

import java.util.List;
import java.util.Locale;

/**
 * 공유 페이지 방문자 종류 3개 (User-Agent 로 거칠게 판정, 값은 저장하지 않음): 링크 미리보기 봇, 인앱 브라우저, 일반 브라우저
 * 봇을 먼저 봄 (카카오톡 미리보기 kakaotalk-scrap 이 인앱 kakaotalk 보다 앞)
 */
public enum ShareVisitorCategory {
    PREVIEW_BOT,
    IN_APP_BROWSER,
    BROWSER;

    // 링크 미리보기·검색 수집기 (소문자 포함 비교)
    private static final List<String> PREVIEW_BOT_MARKERS = List.of("bot", "crawler", "spider", "facebookexternalhit",
            "kakaotalk-scrap", "whatsapp", "embedly", "preview", "yeti", "daumoa");
    // 메신저·SNS 앱 안 브라우저 (Android WebView 는 "; wv)")
    private static final List<String> IN_APP_BROWSER_MARKERS = List.of("kakaotalk", "kakaostory", "naver(inapp",
            "instagram", "fban", "fbav", "fb_iab", "line/", "daumapps", "everytimeapp", "band/", "tiktok",
            "bytedancewebview", "twitter", "; wv)");

    /**
     * User-Agent > 방문자 종류 (없으면 일반 브라우저)
     */
    public static ShareVisitorCategory of(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return BROWSER;
        }
        String lowerUserAgent = userAgent.toLowerCase(Locale.ROOT);
        if (PREVIEW_BOT_MARKERS.stream().anyMatch(lowerUserAgent::contains)) {
            return PREVIEW_BOT;
        }
        if (IN_APP_BROWSER_MARKERS.stream().anyMatch(lowerUserAgent::contains)) {
            return IN_APP_BROWSER;
        }
        return BROWSER;
    }
}
