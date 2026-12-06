import { AppFailure, INVALID_RESPONSE_ERROR_CODE } from '@/core/error/app-failure';

import { toNotificationFeedbackReasons, toNotificationFeedbackResult, toNotificationInterestLinks } from '../mappers/notification-feedback-mapper';
import type {
  NotificationFeedbackInterestLink,
  NotificationFeedbackReason,
  NotificationFeedbackResult,
  NotificationFeedbackSubmission,
} from '../models/notification-feedback';
import { fetchApiData, postApiData } from './secbrief-api-client';

/** 관련 없어요 사유 목록: GET /api/v1/notification-feedback/reasons (#165) */
export async function fetchNotificationFeedbackReasons(): Promise<NotificationFeedbackReason[]> {
  const reasons = toNotificationFeedbackReasons(await fetchApiData<unknown>('/api/v1/notification-feedback/reasons'));
  if (reasons === undefined) throw new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
  return reasons;
}

/** 알림 피드백 보내기: POST /api/v1/notifications/{id}/feedback > 보내게 한 관심 기술 (#165) */
export async function sendNotificationFeedback(
  notificationId: number,
  submission: NotificationFeedbackSubmission,
): Promise<NotificationFeedbackResult> {
  const feedbackResult = toNotificationFeedbackResult(
    await postApiData<unknown>(`/api/v1/notifications/${encodeURIComponent(String(notificationId))}/feedback`, submission),
    submission.kind,
  );
  if (feedbackResult === undefined) throw new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
  return feedbackResult;
}

/** 이 알림을 보내게 한 이 기기의 관심 기술: POST /api/v1/notifications/{id}/interest-links (읽기 전용, #308) */
export async function fetchNotificationInterestLinks(notificationId: number, pushToken: string): Promise<NotificationFeedbackInterestLink[]> {
  const interestLinks = toNotificationInterestLinks(
    await postApiData<unknown>(`/api/v1/notifications/${encodeURIComponent(String(notificationId))}/interest-links`, { pushToken }),
  );
  if (interestLinks === undefined) throw new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
  return interestLinks;
}
