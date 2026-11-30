package kr.suhsaechan.secbrief.application.notification.feedback;

/**
 * 관리자 피드백 수 1행: 종류, 사유 이름(도움됐어요는 null), 건수
 */
public record NotificationFeedbackCountRow(NotificationFeedbackKind kind, String reasonLabel, long feedbackCount) {

    /** 표 이름: 도움됐어요 / 관련 없어요 · 사유 */
    public String toLabel() {
        return kind == NotificationFeedbackKind.HELPFUL ? "도움됐어요" : "관련 없어요 · " + reasonLabel;
    }

    public boolean isHelpful() {
        return kind == NotificationFeedbackKind.HELPFUL;
    }
}
