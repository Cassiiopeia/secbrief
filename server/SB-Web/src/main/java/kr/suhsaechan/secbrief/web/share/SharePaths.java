package kr.suhsaechan.secbrief.web.share;

/**
 * 공유 링크 경로 단일 지점: 기사 미리보기·미리보기 그림, 앱 링크 연결 파일 2개, 미리보기 정적 파일
 * 앱 share-link-config.ts(공유 주소)·+native-intent(앱 경로 변환)와 함께 바꿈
 */
public final class SharePaths {

    // 기사 미리보기: /a/{articleId} (예: /a/123)
    public static final String ARTICLE_PREVIEW_PREFIX = "/a/";
    public static final String ARTICLE_PREVIEW = ARTICLE_PREVIEW_PREFIX + "{articleId}";
    // 링크 미리보기 그림 1200x630 PNG: /a/{articleId}/og.png
    public static final String ARTICLE_OG_IMAGE_SUFFIX = "/og.png";
    public static final String ARTICLE_OG_IMAGE = ARTICLE_PREVIEW + ARTICLE_OG_IMAGE_SUFFIX;
    // 주차 URL이 그대로 남아야 다음 주에 열어도 같은 기간을 보여 줘요.
    public static final String WEEKLY_REPORT_PREFIX = "/weekly/";
    public static final String WEEKLY_REPORT = WEEKLY_REPORT_PREFIX + "{weekStart}";
    public static final String WEEKLY_REPORT_IMAGE = WEEKLY_REPORT + "/og.png";
    public static final String WEEKLY_REPORT_API = "/api/v1/weekly-security-report";
    // iOS 유니버설 링크 연결 파일 (확장자 없음, JSON)
    public static final String APPLE_APP_SITE_ASSOCIATION = "/.well-known/apple-app-site-association";
    // Android 앱 링크 연결 파일
    public static final String ANDROID_ASSET_LINKS = "/.well-known/assetlinks.json";
    // 미리보기 정적 파일 (앱 아이콘, 빌드 시 mobile/assets/images/icon.png 에서 복사)
    public static final String STATIC_PATTERN = "/share/**";
    public static final String APP_ICON = "/share/app-icon.png";
    // 기사 없는 링크 미리보기 그림 (404 화면·그림 실패 대체, 컨트롤러가 그림)
    public static final String DEFAULT_OG_IMAGE = "/share/og-default.png";
    // 공유 화면 버튼 누름 기록: POST /api/v1/share-events?type=OPEN_APP|STORE (#129 가 받는 쪽 추가, 없어도 화면 동작 그대로)
    public static final String SHARE_EVENTS = "/api/v1/share-events";
    // 로그인 없이 여는 공유 경로 (보안 공개 체인)
    public static final String[] PUBLIC_MATCHERS = {
            ARTICLE_PREVIEW_PREFIX + "**", WEEKLY_REPORT_PREFIX + "**",
            APPLE_APP_SITE_ASSOCIATION, ANDROID_ASSET_LINKS, STATIC_PATTERN};

    private SharePaths() {
    }
}
