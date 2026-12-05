import { keepPreviousData, useQuery } from '@tanstack/react-query';

import { fetchArticlesByIds } from '@/data/sources/saved-article-source';
import { readReadArticleIds } from '@/data/sources/read-article-storage';

import { READ_ARTICLE_IDS_QUERY_KEY } from '../articles/use-read-articles';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { toRecentArticleIds } from './profile-view';

// React Query 캐시 키 앞 칸: 최근 본 소식 카드
const RECENT_ARTICLES_QUERY_KEY = 'recent-articles';

/** 최근 본 소식 (기기 읽음 기록, 로그아웃에서도): 최근 순 앞 maximumCount 건의 카드 */
export function useRecentArticles(maximumCount: number) {
  const readIdsQuery = useQuery({ queryKey: READ_ARTICLE_IDS_QUERY_KEY, queryFn: readReadArticleIds, staleTime: QUERY_STALE_MILLISECONDS.manual });
  const recentIds = toRecentArticleIds(readIdsQuery.data ?? []);
  const shownIds = recentIds.slice(0, maximumCount);
  const itemsQuery = useQuery({
    queryKey: [RECENT_ARTICLES_QUERY_KEY, ...shownIds],
    queryFn: () => fetchArticlesByIds(shownIds),
    staleTime: QUERY_STALE_MILLISECONDS.feed,
    enabled: shownIds.length > 0,
    placeholderData: keepPreviousData,
  });
  return {
    itemsQuery,
    items: shownIds.length === 0 ? [] : (itemsQuery.data ?? []),
    totalCount: recentIds.length,
    isEmpty: readIdsQuery.isSuccess && recentIds.length === 0,
  };
}
