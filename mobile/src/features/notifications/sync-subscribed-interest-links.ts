import type { QueryClient } from '@tanstack/react-query';

import { type NotificationFeedbackInterestLink, toInterestsWithSubscribedLinks } from '@/data/models/notification-feedback';
import { readStoredAlertInterests, saveStoredAlertInterests } from '@/data/sources/alert-interest-storage';

import { ALERT_INTERESTS_QUERY_KEY } from '../interests/use-alert-interests';

/** 서버가 받는 중이라고 한 연결 > 기기 관심 기술 (기기에 없던 것만 더함, 저장 + 화면 캐시) */
export async function syncSubscribedInterestLinks(queryClient: QueryClient, links: NotificationFeedbackInterestLink[]): Promise<void> {
  const storedInterests = await readStoredAlertInterests();
  const syncedInterests = toInterestsWithSubscribedLinks(storedInterests, links);
  if (syncedInterests === storedInterests) return;
  await saveStoredAlertInterests(syncedInterests);
  queryClient.setQueryData(ALERT_INTERESTS_QUERY_KEY, syncedInterests);
}
