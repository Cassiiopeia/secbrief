package kr.suhsaechan.secbrief.application.admin.notification;

import java.util.List;

/**
 * 알림 기록 상세: 기록 1행 + 묶인 기사 (알린 순서)
 */
public record AdminNotificationDetail(AdminNotificationRow row, List<AdminNotificationArticleRow> articleRows) {
}
