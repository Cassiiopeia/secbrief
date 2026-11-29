package kr.suhsaechan.secbrief.application.admin.notification;

/**
 * 알림 기기·대기 숫자: 알림 켠 기기, 방해 금지 켠 기기, 아침 요약으로 받는 기기, 관심 기술을 고른 기기,
 * 방해 금지로 보류 중인 푸시, 아침 요약 대기 기사(기기별 합), 접수증 확인 대기 티켓
 */
public record AdminNotificationDeviceStats(long deviceCount, long quietHoursDeviceCount, long digestDeviceCount,
                                           long interestDeviceCount, long heldPushCount, long pendingDigestItemCount,
                                           long pendingReceiptTicketCount) {
}
