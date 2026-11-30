package kr.suhsaechan.secbrief.application.admin.notification;

import java.util.List;
import kr.suhsaechan.secbrief.application.notification.feedback.NotificationFeedbackCountRow;

/**
 * 알림 기록 상세: 기록 1행 + 묶인 기사 (알린 순서) + 피드백 종류·사유별 건수 (#165)
 */
public record AdminNotificationDetail(AdminNotificationRow row, List<AdminNotificationArticleRow> articleRows,
                                      List<NotificationFeedbackCountRow> feedbackCountRows) {
}
