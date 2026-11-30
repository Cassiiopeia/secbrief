package kr.suhsaechan.secbrief.application.notification.feedback;

/**
 * 저장돼 있던 기기의 피드백 (다시 누를 때 비교): 종류, 사유 code(도움됐어요는 null), 오탐 신호였는지
 */
public record StoredNotificationFeedback(NotificationFeedbackKind kind, String reasonCode, boolean isMismatchSignal) {
}
