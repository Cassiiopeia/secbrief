import { useQuery, useQueryClient } from '@tanstack/react-query';
import { useCallback } from 'react';

import { readReadArticleIds, saveReadArticleIds } from '@/data/sources/read-article-storage';

import { sendAccountReadArticlesIfSignedIn } from '../account/account-interest-sync';
import { toReadArticleIdsWith, toReadArticleIdsWithAll } from './read-article-ids';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

// React Query 캐시 키: 기기에 저장된 읽은 기사 ID
export const READ_ARTICLE_IDS_QUERY_KEY = ['read-article-ids'] as const;
const NO_READ_ARTICLE_IDS: string[] = [];

/** 읽은 기사 ID 묶음 (기기 저장값, 앱이 켜져 있는 동안 캐시). 목록에서 읽은 소식을 흐리게 보여 줄 때 씀 */
export function useReadArticleIds(): Set<string> {
  const readArticleIdsQuery = useQuery({ queryKey: READ_ARTICLE_IDS_QUERY_KEY, queryFn: readReadArticleIds, staleTime: QUERY_STALE_MILLISECONDS.manual });
  return new Set(readArticleIdsQuery.data ?? NO_READ_ARTICLE_IDS);
}

/** 기사를 읽음으로 표시하는 함수: 캐시를 먼저 바꾸고 기기에 저장 (저장 실패는 조용히 넘김: 다음에 다시 읽으면 됨) */
export function useMarkArticleRead(): (articleId: string) => void {
  const queryClient = useQueryClient();
  return useCallback(
    (articleId: string) => {
      // 기기 저장값을 먼저 읽어 온 뒤 더함 (앱을 켜자마자 상세로 들어와도 이전 기록을 덮어쓰지 않게)
      void queryClient
        .ensureQueryData({ queryKey: READ_ARTICLE_IDS_QUERY_KEY, queryFn: readReadArticleIds })
        .then((readArticleIds) => {
          if (readArticleIds[readArticleIds.length - 1] === articleId) return;
          if (!readArticleIds.includes(articleId)) sendAccountReadArticlesIfSignedIn([articleId]);
          const nextReadArticleIds = toReadArticleIdsWith(readArticleIds, articleId);
          queryClient.setQueryData(READ_ARTICLE_IDS_QUERY_KEY, nextReadArticleIds);
          return saveReadArticleIds(nextReadArticleIds);
        })
        .catch(() => undefined);
    },
    [queryClient],
  );
}

/** 여러 기사를 한 번에 읽음으로 표시하는 함수 (모두 읽음, #128): 캐시를 먼저 바꾸고 기기에 저장 (실패는 조용히 넘김) */
export function useMarkArticlesRead(): (articleIds: string[]) => void {
  const queryClient = useQueryClient();
  return useCallback(
    (articleIds: string[]) => {
      void queryClient
        .ensureQueryData({ queryKey: READ_ARTICLE_IDS_QUERY_KEY, queryFn: readReadArticleIds })
        .then((readArticleIds) => {
          const nextReadArticleIds = toReadArticleIdsWithAll(readArticleIds, articleIds);
          sendAccountReadArticlesIfSignedIn(articleIds.filter((articleId) => !readArticleIds.includes(articleId)));
          queryClient.setQueryData(READ_ARTICLE_IDS_QUERY_KEY, nextReadArticleIds);
          return saveReadArticleIds(nextReadArticleIds);
        })
        .catch(() => undefined);
    },
    [queryClient],
  );
}
