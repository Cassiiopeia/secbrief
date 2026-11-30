package kr.suhsaechan.secbrief.application.notification.feedback;

import java.util.List;

/**
 * 관련 없어요 사유 목록 응답 (#165, 서버 데이터 순서 그대로)
 */
public record NotificationFeedbackReasonListResponse(List<ReasonResponse> reasons) {

    /** 사유 1개: code, 화면 이름 */
    public record ReasonResponse(String code, String label) {
    }
}
