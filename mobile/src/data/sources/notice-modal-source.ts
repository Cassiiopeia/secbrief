import { type NoticeModalListApiResponse, toNoticeModals } from '../mappers/notice-modal-mapper';
import type { NoticeModal, NoticeModalEvent } from '../models/notice-modal';
import { fetchApiData, postApiData } from './secbrief-api-client';

/** 모달 공지를 받을 플랫폼 (서버가 IOS·ANDROID 만 구분, 웹은 전체 대상만) */
export type NoticeModalPlatform = 'IOS' | 'ANDROID' | 'WEB';

/** 모달 후보 조회: GET /api/v1/notices/modal?platform= (우선순위 순, 없으면 빈 목록) */
export async function fetchNoticeModals(platform: NoticeModalPlatform): Promise<NoticeModal[]> {
  return toNoticeModals(await fetchApiData<NoticeModalListApiResponse>('/api/v1/notices/modal', { platform }));
}

/** 모달 집계 1건: POST /api/v1/notices/{id}/modal-events (기기 정보 없이 사건 이름만) */
export async function postNoticeModalEvent(noticeId: number, event: NoticeModalEvent): Promise<void> {
  await postApiData<unknown>(`/api/v1/notices/${noticeId}/modal-events`, { event });
}
