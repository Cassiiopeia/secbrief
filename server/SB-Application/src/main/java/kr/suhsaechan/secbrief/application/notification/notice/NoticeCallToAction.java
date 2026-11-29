package kr.suhsaechan.secbrief.application.notification.notice;

import java.net.URI;
import java.net.URISyntaxException;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.constant.NoticeCallToActionKind;

/**
 * 공지 버튼 1개 (검증한 값): 여는 곳 종류, 글자(없으면 null > 응답은 기본 글자), 대상(앱 경로 또는 http·https 주소)
 */
public record NoticeCallToAction(NoticeCallToActionKind kind, String label, String target) {

    // 버튼 글자 최대 길이
    public static final int MAXIMUM_LABEL_LENGTH = 20;
    // 버튼 글자를 비웠을 때 앱·관리자 미리보기에 보이는 글자 (이전 앱 빌드의 링크 버튼과 같음)
    public static final String DEFAULT_LABEL = "자세히 보기";
    // 관리자 폼 버튼 종류 값 (없음)
    public static final String NONE_KIND_NAME = "NONE";
    // notification.link_url 열 길이
    public static final int MAXIMUM_LINK_URL_LENGTH = 1000;

    /**
     * 관리자 입력 > 버튼 (없음이면 null): 종류 확인 > 글자 길이 > 대상 (앱 경로 규칙 / http·https 절대 주소)
     */
    public static NoticeCallToAction fromForm(String kindName, String rawLabel, String rawTarget) {
        String trimmedKindName = kindName == null || kindName.isBlank() ? NONE_KIND_NAME : kindName.strip();
        if (NONE_KIND_NAME.equals(trimmedKindName)) {
            return null;
        }
        NoticeCallToActionKind kind = toKind(trimmedKindName);
        String label = rawLabel == null || rawLabel.isBlank() ? null : rawLabel.strip();
        if (label != null && label.length() > MAXIMUM_LABEL_LENGTH) {
            throw new CustomException(ErrorCode.NOTICE_CTA_LABEL_LENGTH);
        }
        String target = rawTarget == null ? "" : rawTarget.strip();
        if (kind == NoticeCallToActionKind.APP_ROUTE && !NoticeAppRoutePolicy.isAllowedAppRoute(target)) {
            throw new CustomException(ErrorCode.NOTICE_CTA_APP_ROUTE_INVALID);
        }
        if (kind == NoticeCallToActionKind.WEB_URL && !isHttpUrl(target)) {
            throw new CustomException(ErrorCode.NOTICE_LINK_URL_INVALID);
        }
        return new NoticeCallToAction(kind, label, target);
    }

    /**
     * 저장된 값 > 버튼 (앱 경로 먼저, 둘 다 없으면 null)
     */
    public static NoticeCallToAction fromStored(String label, String appRoute, String linkUrl) {
        if (appRoute != null) {
            return new NoticeCallToAction(NoticeCallToActionKind.APP_ROUTE, label, appRoute);
        }
        return linkUrl == null ? null : new NoticeCallToAction(NoticeCallToActionKind.WEB_URL, label, linkUrl);
    }

    // notification.link_url 에 넣을 값 (웹 주소 버튼만)
    public String linkUrl() {
        return kind == NoticeCallToActionKind.WEB_URL ? target : null;
    }

    // notice_display.cta_app_route 에 넣을 값 (앱 화면 버튼만)
    public String appRoute() {
        return kind == NoticeCallToActionKind.APP_ROUTE ? target : null;
    }

    public String shownLabel() {
        return label == null ? DEFAULT_LABEL : label;
    }

    private static NoticeCallToActionKind toKind(String kindName) {
        try {
            return NoticeCallToActionKind.valueOf(kindName);
        } catch (IllegalArgumentException exception) {
            throw new CustomException(ErrorCode.NOTICE_CTA_KIND_INVALID);
        }
    }

    private static boolean isHttpUrl(String url) {
        if (url.isEmpty() || url.length() > MAXIMUM_LINK_URL_LENGTH) {
            return false;
        }
        try {
            URI uri = new URI(url);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (URISyntaxException exception) {
            return false;
        }
    }
}
