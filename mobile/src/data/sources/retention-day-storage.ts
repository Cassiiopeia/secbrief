import { DEVICE_STORAGE_KEYS, hasStoredValue, readStoredJson, saveStoredJson } from './device-json-storage';

/** 재방문 집계 날짜 2개 (#127): 첫 실행 서울 날짜, 마지막으로 보낸 서울 날짜 (없으면 undefined) */
export interface AppOpenDays {
  firstOpenedOn?: string;
  lastReportedOn?: string;
}

// 날짜 글자 모양 (YYYY-MM-DD)
const SEOUL_DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

export async function readAppOpenDays(): Promise<AppOpenDays> {
  const [firstOpenedOn, lastReportedOn] = await Promise.all([
    readStoredJson(DEVICE_STORAGE_KEYS.firstOpenedOn, toSeoulDateText, undefined),
    readStoredJson(DEVICE_STORAGE_KEYS.lastAppOpenReportedOn, toSeoulDateText, undefined),
  ]);
  return { firstOpenedOn, lastReportedOn };
}

/** 첫 실행 날짜: 없을 때만 저장, 덮어쓰지 않음 */
export async function saveFirstOpenedOnIfAbsent(firstOpenedOn: string): Promise<void> {
  if (await hasStoredValue(DEVICE_STORAGE_KEYS.firstOpenedOn)) return;
  await saveStoredJson(DEVICE_STORAGE_KEYS.firstOpenedOn, firstOpenedOn);
}

export async function saveLastAppOpenReportedOn(reportedOn: string): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.lastAppOpenReportedOn, reportedOn);
}

function toSeoulDateText(parsedValue: unknown): string | undefined {
  return typeof parsedValue === 'string' && SEOUL_DATE_PATTERN.test(parsedValue) ? parsedValue : undefined;
}
