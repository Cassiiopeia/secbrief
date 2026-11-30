/**
 * 못 보낸 제보 보관함 규칙 (#149): 최대 5건(넘치면 오래된 것부터), 7일·10번 시도 지나면 버림, 3번 실패하면 사진 빼고 보냄
 * 다시 보낼 실패: 연결·시간 초과·서버 5xx·속도 제한·응답 읽기 실패 (입력 거부 4xx 는 다시 보내도 같아 버림)
 */
import { INVALID_RESPONSE_ERROR_CODE, NETWORK_ERROR_CODE, TIMEOUT_ERROR_CODE } from '@/core/error/app-failure';
import type { PendingFeedback } from '@/data/models/feedback';

export const MAXIMUM_PENDING_FEEDBACK_COUNT = 5;
export const MAXIMUM_PENDING_ATTEMPT_COUNT = 10;
// 보관 기간 (7일, 밀리초)
export const PENDING_FEEDBACK_RETENTION_MILLISECONDS = 7 * 24 * 60 * 60 * 1000;
// 사진 빼고 보내기 시작하는 시도 횟수 (기기 임시 사진이 지워졌을 때 계속 실패하지 않게)
export const IMAGE_DROP_ATTEMPT_COUNT = 3;

// 다시 보낼 서버 코드 (5xx 이름 + 속도 제한)
const RETRYABLE_SERVER_ERROR_CODES = ['INTERNAL_SERVER_ERROR', 'IMAGE_STORAGE_ERROR', 'FEEDBACK_RATE_LIMITED'];
const RETRYABLE_APP_ERROR_CODES = [NETWORK_ERROR_CODE, TIMEOUT_ERROR_CODE, INVALID_RESPONSE_ERROR_CODE];
// 본문 없는 HTTP 실패 (예: HTTP_502)
const HTTP_SERVER_ERROR_PATTERN = /^HTTP_5\d\d$/;

export function isRetryableFeedbackFailure(errorCode: string): boolean {
  return RETRYABLE_APP_ERROR_CODES.includes(errorCode) || RETRYABLE_SERVER_ERROR_CODES.includes(errorCode) || HTTP_SERVER_ERROR_PATTERN.test(errorCode);
}

/** 보관함에 넣기 (최대 5건, 넘치면 오래된 것부터 버림) */
export function toOutboxWithAdded(pendingFeedbacks: PendingFeedback[], addedFeedback: PendingFeedback): PendingFeedback[] {
  return [...pendingFeedbacks, addedFeedback].slice(-MAXIMUM_PENDING_FEEDBACK_COUNT);
}

/** 아직 보낼 만한 항목만 (7일·10번 넘으면 버림) */
export function toLivePendingFeedbacks(pendingFeedbacks: PendingFeedback[], now: Date): PendingFeedback[] {
  return pendingFeedbacks.filter(
    (pendingFeedback) =>
      pendingFeedback.attemptCount < MAXIMUM_PENDING_ATTEMPT_COUNT &&
      now.getTime() - Date.parse(pendingFeedback.queuedAt) <= PENDING_FEEDBACK_RETENTION_MILLISECONDS,
  );
}

/** 이번 시도에 보낼 사진 (3번 실패한 뒤로는 사진 없이) */
export function toImagesForAttempt(pendingFeedback: PendingFeedback): PendingFeedback['images'] {
  return pendingFeedback.attemptCount >= IMAGE_DROP_ATTEMPT_COUNT ? [] : pendingFeedback.images;
}

/** 실패한 항목 > 시도 횟수 1 더함 */
export function toFailedAttempt(pendingFeedback: PendingFeedback): PendingFeedback {
  return { ...pendingFeedback, attemptCount: pendingFeedback.attemptCount + 1 };
}
