import { useState } from 'react';

// 한 번에 더 보이는 건수 (목록 아래에 최근 본 소식이 이어져 처음에는 짧게)
const VISIBLE_STEP_COUNT = 20;

/** 앞에서부터 보일 건수 + 더 보기 */
export function useVisibleCount(totalCount: number) {
  const [visibleCount, setVisibleCount] = useState(VISIBLE_STEP_COUNT);
  return { visibleCount, hasMore: totalCount > visibleCount, showMore: () => setVisibleCount((count) => count + VISIBLE_STEP_COUNT) };
}
