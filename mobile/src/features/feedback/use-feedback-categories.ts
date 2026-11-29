import { useQuery } from '@tanstack/react-query';

import { fetchFeedbackCategories } from '@/data/sources/feedback-source';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

/** 제보 종류 (서버 데이터, #149): 못 받으면 종류 칸 없이 보냄 (서버가 기본 종류로 저장). 자주 바뀌지 않아 reference 단계(10분) */
export function useFeedbackCategories() {
  return useQuery({ queryKey: ['feedback-categories'], queryFn: fetchFeedbackCategories, staleTime: QUERY_STALE_MILLISECONDS.reference });
}
