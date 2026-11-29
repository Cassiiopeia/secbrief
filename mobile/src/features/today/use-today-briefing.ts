import { useQuery } from '@tanstack/react-query';

import { fetchTodayBriefing } from '@/data/sources/today-briefing-source';

import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { toTodayViewState } from './today-view-state';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

// React Query 캐시 키: 오늘 브리핑
export const TODAY_BRIEFING_QUERY_KEY = ['today-briefing'] as const;

/** 오늘 브리핑 조회: 서버 > 화면 표시 상태 (상대 시각은 변환 시점 기준) */
export function useTodayBriefing() {
  // 주제 바로가기·동향 이름은 카탈로그: 받으면 다시 그림 (select 를 다시 돌림)
  useTagCatalogIndex();
  return useQuery({
    queryKey: TODAY_BRIEFING_QUERY_KEY,
    queryFn: fetchTodayBriefing,
    staleTime: QUERY_STALE_MILLISECONDS.feed,
    select: (briefing) => toTodayViewState(briefing, new Date()),
  });
}
