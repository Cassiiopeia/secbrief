import { type QueryClient, useQuery, useQueryClient } from '@tanstack/react-query';

import { toAppFailure } from '@/core/error/app-failure';
import type { AccountState } from '@/data/models/account';
import { fetchFollowedStories, saveFollowedStoryAlert } from '@/data/sources/followed-article-source';
import { showSbToast } from '@/design';

import { ACCOUNT_STATE_QUERY_KEY, FOLLOWED_STORIES_QUERY_KEY } from '../account/account-query-keys';
import { toFailureToastMessage } from '../account/account-texts';
import { useAccountSummary } from '../account/use-account-summary';
import { enableAccountAlertPush } from '../notifications/account-alert-push';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

/** 관심 사안 목록 (부를 때마다 서버가 새 소식 기준 시각을 갱신) */
export function useFollowedStories() {
  return useQuery({ queryKey: FOLLOWED_STORIES_QUERY_KEY, queryFn: fetchFollowedStories, staleTime: QUERY_STALE_MILLISECONDS.live });
}

/** 새 소식 알림 켬·끔 (계정 설정): 아직 모르면 isEnabled undefined */
export function useFollowedStoryAlert() {
  const queryClient = useQueryClient();
  const isEnabled = useAccountSummary().data?.isFollowedStoryAlertEnabled;
  return { isEnabled, setIsEnabled: (isNextEnabled: boolean) => void changeFollowedStoryAlert(queryClient, isNextEnabled) };
}

/** 화면 먼저 > 계정에 저장 > 실패하면 되돌리고 알림 */
async function changeFollowedStoryAlert(queryClient: QueryClient, isEnabled: boolean): Promise<void> {
  const applyToCache = (isCachedEnabled: boolean) =>
    queryClient.setQueryData<AccountState>(ACCOUNT_STATE_QUERY_KEY, (state) =>
      state === undefined ? state : { ...state, isFollowedStoryAlertEnabled: isCachedEnabled },
    );
  applyToCache(isEnabled);
  try {
    await saveFollowedStoryAlert(isEnabled);
    if (isEnabled) await enableAccountAlertPush(queryClient); // (알림을 받을 기기, #426)
  } catch (error) {
    applyToCache(!isEnabled);
    const failure = toAppFailure(error);
    showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
  }
}
