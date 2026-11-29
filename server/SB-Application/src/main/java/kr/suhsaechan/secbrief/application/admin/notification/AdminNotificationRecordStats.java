package kr.suhsaechan.secbrief.application.admin.notification;

/**
 * 최근 7일 알림 기록 수 (탭별)와 누름 수 합
 */
public record AdminNotificationRecordStats(long commonAlertCount, long deviceAlertCount, long digestCount,
                                           long openCount) {
}
