import { useQuery } from '@tanstack/react-query';

import { fetchFeedbackCategories } from '@/data/sources/feedback-source';

// 종류는 자주 바뀌지 않음 (10분, 밀리초)
const FEEDBACK_CATEGORY_STALE_MILLISECONDS = 10 * 60 * 1000;

/** 제보 종류 (서버 데이터, #149): 못 받으면 종류 칸 없이 보냄 (서버가 기본 종류로 저장) */
export function useFeedbackCategories() {
  return useQuery({ queryKey: ['feedback-categories'], queryFn: fetchFeedbackCategories, staleTime: FEEDBACK_CATEGORY_STALE_MILLISECONDS });
}
