import { useQuery } from '@tanstack/react-query';

import { fetchNotificationInterestLinks } from '@/data/sources/notification-feedback-source';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { findPushTokenWithoutAsking } from './push-registration-service';

/** 알림 1건을 보내게 한 이 기기의 관심 기술 (#308, 시트를 열 때마다 새로). 푸시 토큰이 없는 기기는 빈 목록 */
export function useNotificationInterestLinks(notificationId: number) {
  return useQuery({
    queryKey: ['notification-interest-links', notificationId],
    queryFn: async () => {
      const pushToken = await findPushTokenWithoutAsking();
      return pushToken === undefined ? [] : fetchNotificationInterestLinks(notificationId, pushToken);
    },
    staleTime: QUERY_STALE_MILLISECONDS.live,
    gcTime: 0,
  });
}
