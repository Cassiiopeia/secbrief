import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

/** 마지막 평점 요청: 서울 날짜(YYYY-MM-DD), 그때 앱 버전 (#345) */
export interface StoreReviewRequestRecord {
  requestedOn: string;
  appVersion: string;
}

/** 마지막 요청 기록 (없음·깨진 값 > undefined) */
export async function readStoreReviewRequest(): Promise<StoreReviewRequestRecord | undefined> {
  return readStoredJson(DEVICE_STORAGE_KEYS.storeReviewRequest, toStoreReviewRequestRecord, undefined);
}

export async function saveStoreReviewRequest(record: StoreReviewRequestRecord): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.storeReviewRequest, record);
}

function toStoreReviewRequestRecord(parsedValue: unknown): StoreReviewRequestRecord | undefined {
  const record = parsedValue as Partial<StoreReviewRequestRecord> | null;
  return typeof record?.requestedOn === 'string' && typeof record.appVersion === 'string'
    ? { requestedOn: record.requestedOn, appVersion: record.appVersion }
    : undefined;
}
