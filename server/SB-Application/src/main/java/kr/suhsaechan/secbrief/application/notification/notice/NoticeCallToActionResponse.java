package kr.suhsaechan.secbrief.application.notification.notice;

import kr.suhsaechan.secbrief.member.constant.NoticeCallToActionKind;

/**
 * 공지 버튼 응답: 여는 곳 종류(APP_ROUTE·WEB_URL), 보일 글자(비웠으면 "자세히 보기"), 대상(앱 경로·웹 주소)
 */
public record NoticeCallToActionResponse(NoticeCallToActionKind kind, String label, String target) {

    public static NoticeCallToActionResponse from(NoticeCallToAction callToAction) {
        return callToAction == null
                ? null
                : new NoticeCallToActionResponse(callToAction.kind(), callToAction.shownLabel(), callToAction.target());
    }
}
