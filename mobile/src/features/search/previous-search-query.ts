// 이어 찾기로 보는 간격 (30초, 서버 검색어 집계의 바로 다시 검색 기준, #166)
export const PREVIOUS_SEARCH_WINDOW_MILLISECONDS = 30_000;

/** 지난 검색 1건: 검색어 + 보낸 시각 */
export interface PreviousSearch {
  query: string;
  searchedAtMilliseconds: number;
}

/** 앞 검색어 고르기: 30초 안 + 다른 검색어일 때만 (없으면 undefined) */
export function toPreviousSearchQuery(
  previousSearch: PreviousSearch | undefined,
  query: string,
  nowMilliseconds: number,
): string | undefined {
  if (previousSearch === undefined || previousSearch.query === query) return undefined;
  const elapsedMilliseconds = nowMilliseconds - previousSearch.searchedAtMilliseconds;
  return elapsedMilliseconds <= PREVIOUS_SEARCH_WINDOW_MILLISECONDS ? previousSearch.query : undefined;
}
