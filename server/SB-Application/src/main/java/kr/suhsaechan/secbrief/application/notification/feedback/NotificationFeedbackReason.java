package kr.suhsaechan.secbrief.application.notification.feedback;

/**
 * 관련 없어요 사유 1개 (notification_feedback_reason 행): code, 화면 이름, 관심 기술 연결이 틀렸다는 신호인지
 */
public record NotificationFeedbackReason(String code, String label, boolean isMismatchSignal) {
}
