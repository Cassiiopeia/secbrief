import { type QueryClient, useQueryClient } from '@tanstack/react-query';
import { useFocusEffect } from 'expo-router';
import { useCallback } from 'react';

import { ACCOUNT_QUERY_KEY_ROOT } from '../account/account-query-keys';
import { usePullRefresh } from '../articles/use-pull-refresh';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY, SAVED_ARTICLE_ITEMS_QUERY_KEY } from '../saved-articles/saved-article-query-keys';

/** 프로필 값 새로 받기: 탭에 들어올 때 + 당겨서 (상세에서 누른 저장·좋아요·관심이 바로 보이게) */
export function useProfileRefresh() {
  const queryClient = useQueryClient();
  useFocusEffect(
    useCallback(() => {
      void refreshProfileQueries(queryClient);
    }, [queryClient]),
  );
  return usePullRefresh(() => refreshProfileQueries(queryClient));
}

// 화면에 떠 있는 계정 조회만 다시 부름 (로그아웃이면 부를 것 없음)
async function refreshProfileQueries(queryClient: QueryClient): Promise<void> {
  const queryKeys = [ACCOUNT_QUERY_KEY_ROOT, SAVED_ARTICLE_ENTRIES_QUERY_KEY, SAVED_ARTICLE_ITEMS_QUERY_KEY];
  await Promise.all(queryKeys.map((queryKey) => queryClient.invalidateQueries({ queryKey }, { cancelRefetch: false })));
}
