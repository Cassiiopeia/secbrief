/**
 * 평점 요청 실행 (#345): 신호 모으기 > 판정 > 기록 > 스토어 창 (한 실행에 1번, 실패는 조용히 넘김)
 */
import { appInfo } from '@/core/config/app-info';
import { readDiagnosticRecords } from '@/core/diagnostics/app-diagnostic-recorder';
import { toSeoulDate } from '@/core/format/seoul-date-formatter';
import { isStoreReviewAvailable, requestStoreReview } from '@/data/sources/device-store-review-client';
import { readReadArticleIds } from '@/data/sources/read-article-storage';
import { readAppOpenDays, saveFirstOpenedOnIfAbsent } from '@/data/sources/retention-day-storage';
import { readStoreReviewRequest, saveStoreReviewRequest } from '@/data/sources/store-review-storage';

import { shouldRequestStoreReview } from './store-review-decision';

let hasRequestedThisSession = false;

/** 앱 시작 때 첫 실행 서울 날짜 남기기 (이미 있으면 그대로, 실패는 다음 시작에 다시) */
export async function rememberFirstOpenedOn(now: Date = new Date()): Promise<void> {
  try {
    await saveFirstOpenedOnIfAbsent(toSeoulDate(now));
  } catch {
    // 저장 실패는 앱 사용과 무관
  }
}

export async function requestStoreReviewIfEligible(now: Date = new Date()): Promise<void> {
  if (hasRequestedThisSession) return;
  try {
    const [{ firstOpenedOn }, readArticleIds, lastRequest] = await Promise.all([
      readAppOpenDays(),
      readReadArticleIds(),
      readStoreReviewRequest(),
    ]);
    const today = toSeoulDate(now);
    const isEligible = shouldRequestStoreReview({
      today,
      firstOpenedOn,
      readArticleCount: readArticleIds.length,
      appVersion: appInfo.version,
      lastRequest,
      hasSessionError: hasSessionError(),
    });
    if (!isEligible || hasRequestedThisSession || !(await isStoreReviewAvailable())) return;
    // 창이 실패해도 다시 조르지 않게 기록 먼저
    hasRequestedThisSession = true;
    await saveStoreReviewRequest({ requestedOn: today, appVersion: appInfo.version });
    await requestStoreReview();
  } catch {
    // 평점 요청 실패는 앱 사용과 무관
  }
}

/** 테스트 전용: 새 실행처럼 되돌림 */
export function resetStoreReviewSessionForTest(): void {
  hasRequestedThisSession = false;
}

// 이번 실행에서 실패한 API 호출·JS 오류가 있었는지 (불편을 겪은 직후에는 묻지 않음)
function hasSessionError(): boolean {
  const { apiCalls, jsErrors } = readDiagnosticRecords();
  return jsErrors.length > 0 || apiCalls.some((apiCall) => apiCall.errorCode !== undefined);
}
