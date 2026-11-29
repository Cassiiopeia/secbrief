import { type NoticeModalSnoozeRecords, toNoticeModalSnoozeRecords } from '../models/notice-modal';
import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

/** 기기에 저장된 "일주일간 보지 않기" 기록 (없음·읽기 실패·깨진 값 > 빈 기록) */
export async function readNoticeModalSnoozeRecords(): Promise<NoticeModalSnoozeRecords> {
  return readStoredJson(DEVICE_STORAGE_KEYS.noticeModalSnoozes, toNoticeModalSnoozeRecords, {});
}

/** 보지 않기 기록 저장 */
export async function saveNoticeModalSnoozeRecords(snoozeRecords: NoticeModalSnoozeRecords): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.noticeModalSnoozes, snoozeRecords);
}
