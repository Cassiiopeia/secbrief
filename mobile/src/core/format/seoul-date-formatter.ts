/**
 * 서울 날짜 표기 (재방문 집계 #127): 기기 시간대와 상관없이 서버 집계 날짜와 같게
 */
// 한국 표준시 UTC+9 (일광 절약 시간 없음)
const SEOUL_UTC_OFFSET_MILLISECONDS = 9 * 60 * 60 * 1000;
// ISO 글자 앞 10자리 = YYYY-MM-DD
const ISO_DATE_LENGTH = 10;

/** 시각 > 서울 날짜 (예: 2026-12-01) */
export function toSeoulDate(dateTime: Date): string {
  return new Date(dateTime.getTime() + SEOUL_UTC_OFFSET_MILLISECONDS).toISOString().slice(0, ISO_DATE_LENGTH);
}
