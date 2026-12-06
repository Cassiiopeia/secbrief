import type { QueryClient } from '@tanstack/react-query';

import { toAppFailure } from '@/core/error/app-failure';
import type { NotificationFeedbackInterestLink } from '@/data/models/notification-feedback';
import { showSbToast } from '@/design';

import { toSubscriptionFailedMessage } from '../interests/interest-subscription-texts';
import { ALERT_INTERESTS_QUERY_KEY } from '../interests/use-alert-interests';
import { NOTIFICATION_ROW_ACTION_TEXTS } from './notification-row-action-texts';
import { saveSingleAlertInterest } from './push-registration-service';
import { syncSubscribedInterestLinks } from './sync-subscribed-interest-links';

/** 알림함에서 관심 기술 1개 끄기 (#308): 기기 값 맞춤 > 끄기 저장 > 알림 막대(되돌리기). 시트가 닫힌 뒤에도 끝까지 처리 */
export async function muteNotificationInterest(queryClient: QueryClient, link: NotificationFeedbackInterestLink): Promise<void> {
  const isMuted = await saveInterestSubscription(queryClient, link, false);
  if (!isMuted) return;
  showSbToast(NOTIFICATION_ROW_ACTION_TEXTS.mutedMessage, {
    label: NOTIFICATION_ROW_ACTION_TEXTS.undoLabel,
    onPress: () => void saveInterestSubscription(queryClient, link, true),
  });
}

// 성공 true, 실패는 에러 코드 알림 막대 + false
async function saveInterestSubscription(queryClient: QueryClient, link: NotificationFeedbackInterestLink, isSubscribed: boolean): Promise<boolean> {
  try {
    if (!isSubscribed) await syncSubscribedInterestLinks(queryClient, [link]); // (기기에 없던 연결도 끌 수 있게)
    const result = await saveSingleAlertInterest({ kind: link.kind, code: link.code }, isSubscribed);
    queryClient.setQueryData(ALERT_INTERESTS_QUERY_KEY, result.interests);
    return true;
  } catch (error) {
    showSbToast(toSubscriptionFailedMessage(isSubscribed, toAppFailure(error).errorCode));
    return false;
  }
}
