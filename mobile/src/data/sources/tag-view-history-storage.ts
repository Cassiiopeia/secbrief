import { EMPTY_TAG_VIEW_HISTORY, type TagViewHistory, toTagViewHistory } from '../models/tag-view-history';
import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

/** 기기에 저장된 분야·생태계·제품 본 기록 (없음·깨진 값 > 빈 기록) */
export async function readStoredTagViewHistory(): Promise<TagViewHistory> {
  return readStoredJson(DEVICE_STORAGE_KEYS.tagViewHistory, toTagViewHistory, EMPTY_TAG_VIEW_HISTORY);
}

export async function saveStoredTagViewHistory(history: TagViewHistory): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.tagViewHistory, history);
}
