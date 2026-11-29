package kr.suhsaechan.secbrief.application.feedback.admin;

import kr.suhsaechan.secbrief.member.feedback.FeedbackStatus;

/**
 * 관리자 제보 목록 조건 (모두 선택, 빈 값은 조건 없음): 상태, 종류, 플랫폼, 앱 버전, 에러 코드, 요청 id, 쪽(0부터)
 */
public record AdminFeedbackSearch(FeedbackStatus status, String categoryCode, String platform, String appVersion,
                                  String errorCode, String requestId, int pageIndex) {

    public AdminFeedbackSearch {
        categoryCode = toNullIfBlank(categoryCode);
        platform = toNullIfBlank(platform);
        appVersion = toNullIfBlank(appVersion);
        errorCode = toNullIfBlank(errorCode);
        requestId = toNullIfBlank(requestId);
        pageIndex = Math.max(0, pageIndex);
    }

    private static String toNullIfBlank(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
