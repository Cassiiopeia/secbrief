import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useRef } from 'react';

import { fetchArticleSearch } from '@/data/sources/article-search-source';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { type PreviousSearch, toPreviousSearchQuery } from './previous-search-query';

// 검색 결과 건수 (상위 N건, 다음 페이지 없음)
const SEARCH_RESULT_SIZE = 30;

/**
 * 소식 검색: 검색어가 있을 때만 조회. 다음 검색어 결과가 올 때까지 앞 결과를 그대로 보여 줌 (깜박임 방지)
 * 같은 화면에서 30초 안에 이어 찾으면 앞 검색어를 함께 보냄 (서버 검색 실패 집계, 결과에는 영향 없음, #166)
 */
export function useArticleSearch(searchQuery: string | undefined) {
  const previousSearchReference = useRef<PreviousSearch | undefined>(undefined);
  return useQuery({
    queryKey: ['articles', 'search', searchQuery],
    queryFn: () => {
      const query = searchQuery ?? '';
      const nowMilliseconds = Date.now();
      const previousQuery = toPreviousSearchQuery(previousSearchReference.current, query, nowMilliseconds);
      previousSearchReference.current = { query, searchedAtMilliseconds: nowMilliseconds };
      return fetchArticleSearch(query, SEARCH_RESULT_SIZE, previousQuery);
    },
    enabled: searchQuery !== undefined,
    staleTime: QUERY_STALE_MILLISECONDS.detail,
    placeholderData: keepPreviousData,
  });
}
