import { NotificationFeedbackSheet } from './notification-feedback-sheet';
import { useNotificationFeedback } from './use-notification-feedback';

/** 알림함 행의 관련 없어요 시트 (#165): 고른 알림 1건, 붙자마자 사유 시트 (다른 알림을 고르면 key 로 새로) */
export function NotificationInboxFeedbackSheet({ notificationId }: { notificationId: number }) {
  const feedback = useNotificationFeedback(notificationId, true);
  return <NotificationFeedbackSheet feedback={feedback} />;
}
