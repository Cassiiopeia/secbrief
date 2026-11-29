package kr.suhsaechan.secbrief.web.share;

import java.util.regex.Pattern;

/**
 * 공유 페이지 방문자: 기기(Android·iOS·데스크톱) + 앱 안 브라우저 > 앱 열기 주소·자동 시도 여부
 * 자동 시도: Android 전부(intent, 앱 없으면 Play 스토어), iOS 는 앱 안 브라우저만(Safari 는 없는 스킴에 오류 창), 데스크톱 안 함
 */
public record ShareVisitor(ShareVisitorPlatform platform, InAppBrowser inAppBrowser) {

    private static final Pattern IOS_PATTERN = Pattern.compile("iPhone|iPad|iPod");
    private static final Pattern ANDROID_PATTERN = Pattern.compile("Android");

    /** User-Agent > 방문자 (없거나 모르면 데스크톱·앱 안 브라우저 아님) */
    public static ShareVisitor fromUserAgent(String userAgent) {
        return new ShareVisitor(toPlatform(userAgent), InAppBrowser.fromUserAgent(userAgent));
    }

    public boolean isAndroid() {
        return platform == ShareVisitorPlatform.ANDROID;
    }

    public boolean isIos() {
        return platform == ShareVisitorPlatform.IOS;
    }

    public boolean isDesktop() {
        return platform == ShareVisitorPlatform.DESKTOP;
    }

    public boolean isInAppBrowser() {
        return inAppBrowser != InAppBrowser.NONE;
    }

    /** 페이지를 열자마자 앱 열기를 시도할지 */
    public boolean shouldTryAutoOpen() {
        return isAndroid() || (isIos() && isInAppBrowser());
    }

    /** 앱 열기 주소: Android > intent(앱 없으면 Play 스토어), 그 밖 > 앱 스킴 */
    public String toAppOpenUrl(String appSchemeUrl, String androidIntentUrl) {
        return isAndroid() ? androidIntentUrl : appSchemeUrl;
    }

    private static ShareVisitorPlatform toPlatform(String userAgent) {
        if (userAgent == null) {
            return ShareVisitorPlatform.DESKTOP;
        }
        if (ANDROID_PATTERN.matcher(userAgent).find()) {
            return ShareVisitorPlatform.ANDROID;
        }
        return IOS_PATTERN.matcher(userAgent).find() ? ShareVisitorPlatform.IOS : ShareVisitorPlatform.DESKTOP;
    }
}
