package kr.suhsaechan.secbrief.web.share;

import java.util.List;
import java.util.Locale;

/**
 * 공유 페이지 방문 집계 종류 3개 (User-Agent 로 판정, 값은 저장하지 않음): 링크 미리보기 봇, 인앱 브라우저, 일반 브라우저
 * 봇을 먼저 봄 (카카오톡 미리보기 kakaotalk-scrap), 인앱 판정은 공유 화면 앱 열기와 같은 InAppBrowser 한 곳
 */
public enum ShareVisitorCategory {
    PREVIEW_BOT,
    IN_APP_BROWSER,
    BROWSER;

    // 링크 미리보기·검색 수집기 (소문자 포함 비교)
    private static final List<String> PREVIEW_BOT_MARKERS = List.of("bot", "crawler", "spider", "facebookexternalhit",
            "kakaotalk-scrap", "whatsapp", "embedly", "preview", "yeti", "daumoa");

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
        if (InAppBrowser.fromUserAgent(userAgent) != InAppBrowser.NONE) {
            return IN_APP_BROWSER;
        }
        return BROWSER;
    }
}
