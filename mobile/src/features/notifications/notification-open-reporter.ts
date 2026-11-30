import { sendNotificationOpen } from '@/data/sources/notification-source';

/** 알림 누름 보고 함수: 보냈으면 true, 이번 실행에서 이미 보낸 번호면 false */
export type NotificationOpenReporter = (notificationId: number) => boolean;

/**
 * 알림 누름 보고기 생성 (#147): 앱 실행 1번에 번호마다 1번만 보냄 > 응답을 기다리지 않음 > 실패는 조용히 넘김
 * 화면 이동은 보고와 상관없이 그대로 (서버가 아직 모르는 경로여도 영향 없음)
 */
export function createNotificationOpenReporter(sendOpen: (notificationId: number) => Promise<void>): NotificationOpenReporter {
  const reportedNotificationIds = new Set<number>();
  return (notificationId) => {
    if (reportedNotificationIds.has(notificationId)) return false;
    reportedNotificationIds.add(notificationId);
    sendOpen(notificationId).catch(() => undefined);
    return true;
  };
}

/** 앱 전체에서 하나 (푸시 알림 누름, 알림함에서 열기 공통) */
export const reportNotificationOpenedOnce: NotificationOpenReporter = createNotificationOpenReporter(sendNotificationOpen);
