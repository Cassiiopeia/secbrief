import { AppFailure, INVALID_RESPONSE_ERROR_CODE } from '@/core/error/app-failure';

import { toPaperDetail, toPaperDigestNotification, toPaperPage, toPaperTopics, toPaperTrend } from '../mappers/paper-mapper';
import { isNonArrayObject } from '../mappers/unknown-value-guards';
import type { PushPlatform } from '../models/alert-category';
import type { PaperDetail, PaperDigestNotification, PaperPage, PaperTopic, PaperTrend } from '../models/paper';
import { type PaperDigestSettings, toPaperDigestSettings } from '../models/paper-digest-settings';
import { fetchApiData, putApiData } from './secbrief-api-client';

/**
 * 보안 논문 API (#193, 인증 없음): 분야, 목록(cursor), 상세, 주간 트렌드, 묶음 알림 설정·상세
 */

/** 보이는 연구 분야 (순서대로): GET /api/v1/papers/topics */
export async function fetchPaperTopics(): Promise<PaperTopic[]> {
  return toPaperTopics(await fetchApiData<unknown>('/api/v1/papers/topics'));
}

/** 논문 목록 한 페이지 (최신 게시순, 분야 없으면 전체): GET /api/v1/papers */
export async function fetchPaperPage(topicCode: string | undefined, cursor?: string): Promise<PaperPage> {
  return toPaperPage(await fetchApiData<unknown>('/api/v1/papers', { topicCode, cursor }));
}

/** 논문 상세: GET /api/v1/papers/{paperId} (없거나 숨김은 RESOURCE_NOT_FOUND) */
export async function fetchPaperDetail(paperId: string): Promise<PaperDetail> {
  const detail = toPaperDetail(await fetchApiData<unknown>(`/api/v1/papers/${encodeURIComponent(paperId)}`));
  if (detail === undefined) throw toInvalidPaperResponseFailure();
  return detail;
}

/** 주간 트렌드 (주를 주지 않으면 트렌드가 있는 가장 최근 주): GET /api/v1/papers/trends */
export async function fetchPaperTrend(weekStartDate?: string): Promise<PaperTrend> {
  return toPaperTrend(await fetchApiData<unknown>('/api/v1/papers/trends', { weekStartDate }));
}

/** 묶음 알림 설정 요청 (토큰·플랫폼 필수, 시간대는 지금 기기 값) */
export interface PaperDigestSettingsRequest extends PaperDigestSettings {
  pushToken: string;
  platform: PushPlatform;
  timeZone: string;
}

/** 저장된 묶음 알림 설정 + 서버 기기 행이 남았는지 */
export interface SavedPaperDigestSettings {
  settings: PaperDigestSettings;
  isDeviceRegistered: boolean;
}

/** 묶음 알림 설정 저장: PUT /api/v1/push-devices/paper-digest (다른 알림 설정은 그대로) */
export async function savePaperDigestSettings(request: PaperDigestSettingsRequest): Promise<SavedPaperDigestSettings> {
  const response = await putApiData<unknown>('/api/v1/push-devices/paper-digest', request);
  const settings = toPaperDigestSettings(response);
  if (settings === undefined) throw toInvalidPaperResponseFailure();
  // 끄면서 받을 알림이 하나도 없어 서버가 기기 행을 지웠으면 false
  const isDeviceRegistered = !isNonArrayObject(response) || response.isDeviceRegistered !== false;
  return { settings, isDeviceRegistered };
}

/** 논문 묶음 알림 상세: GET /api/v1/notifications/{id} 의 paperDigest (다른 종류 알림이면 응답 오류) */
export async function fetchPaperDigestNotification(notificationId: string): Promise<PaperDigestNotification> {
  const digest = toPaperDigestNotification(await fetchApiData<unknown>(`/api/v1/notifications/${encodeURIComponent(notificationId)}`));
  if (digest === undefined) throw toInvalidPaperResponseFailure();
  return digest;
}

function toInvalidPaperResponseFailure(): AppFailure {
  return new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
}
