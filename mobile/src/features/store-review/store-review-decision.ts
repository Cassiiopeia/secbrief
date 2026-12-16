/**
 * 평점 요청 판정 (#345): 잘 쓰는 사용자 + 빈도 제한
 */
import type { StoreReviewRequestRecord } from '@/data/sources/store-review-storage';

// 첫 실행 뒤 최소 일수
export const MINIMUM_DAYS_SINCE_FIRST_OPEN = 3;
// 최소 읽은 기사 수
export const MINIMUM_READ_ARTICLE_COUNT = 5;
// 다시 요청하기까지 최소 일수
export const MINIMUM_DAYS_BETWEEN_REQUESTS = 120;

const MILLISECONDS_PER_DAY = 24 * 60 * 60 * 1000;
const ARTICLE_DETAIL_PATH_PREFIX = '/articles/';
// 기사에서 돌아오면 요청해도 되는 목록 화면
const LIST_PATHS: readonly string[] = ['/', '/news', '/vulnerability', '/explore', '/profile', '/profile/recent', '/search', '/notifications'];
const BROWSE_PATH_PREFIX = '/browse/';

export interface StoreReviewSignals {
  today: string;
  firstOpenedOn?: string;
  readArticleCount: number;
  appVersion: string;
  lastRequest?: StoreReviewRequestRecord;
  hasSessionError: boolean;
}

/** 기사 상세 > 목록 화면 이동인지 (읽는 중에는 끼어들지 않음) */
export function isReturnFromArticle(previousPath: string, currentPath: string): boolean {
  return (
    previousPath.startsWith(ARTICLE_DETAIL_PATH_PREFIX) &&
    (LIST_PATHS.includes(currentPath) || currentPath.startsWith(BROWSE_PATH_PREFIX))
  );
}

/** 조건 5개: 오류 없음, 첫 실행 3일, 기사 5개, 같은 버전 요청 없음, 지난 요청 뒤 120일 */
export function shouldRequestStoreReview(signals: StoreReviewSignals): boolean {
  const { today, firstOpenedOn, readArticleCount, appVersion, lastRequest, hasSessionError } = signals;
  if (hasSessionError || firstOpenedOn === undefined) return false;
  if (toDaysBetween(firstOpenedOn, today) < MINIMUM_DAYS_SINCE_FIRST_OPEN) return false;
  if (readArticleCount < MINIMUM_READ_ARTICLE_COUNT) return false;
  if (lastRequest === undefined) return true;
  return lastRequest.appVersion !== appVersion && toDaysBetween(lastRequest.requestedOn, today) >= MINIMUM_DAYS_BETWEEN_REQUESTS;
}

// 날짜 글자(YYYY-MM-DD) 사이 일수
function toDaysBetween(fromDate: string, toDate: string): number {
  return (Date.parse(toDate) - Date.parse(fromDate)) / MILLISECONDS_PER_DAY;
}
