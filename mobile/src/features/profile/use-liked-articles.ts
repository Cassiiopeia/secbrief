import { useInfiniteQuery } from '@tanstack/react-query';

import { fetchLikedArticles } from '@/data/sources/article-like-source';

import { LIKED_ARTICLES_QUERY_KEY } from '../account/account-query-keys';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

/** 좋아요한 소식 (최근에 누른 순, 커서로 이어 받기) */
export function useLikedArticles() {
  return useInfiniteQuery({
    queryKey: LIKED_ARTICLES_QUERY_KEY,
    queryFn: ({ pageParam }) => fetchLikedArticles(pageParam),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
    staleTime: QUERY_STALE_MILLISECONDS.live,
  });
}
