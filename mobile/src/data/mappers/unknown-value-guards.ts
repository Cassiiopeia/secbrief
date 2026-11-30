/**
 * 서버 응답·저장값 같은 unknown 값 모양 판정·글 정리 (매퍼·API 클라이언트 공용)
 */

/** 객체인지 (null 아님, 배열도 객체로 봄) */
export function isObject(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

/** 배열이 아닌 객체인지 */
export function isNonArrayObject(value: unknown): value is Record<string, unknown> {
  return isObject(value) && !Array.isArray(value);
}

/** 받은 값 > 앞뒤 빈칸을 뺀 글 (글이 아니거나 빈 글·공백만 있는 글이면 없음) */
export function toNonBlankText(value: unknown): string | undefined {
  if (typeof value !== 'string') return undefined;
  const trimmedText = value.trim();
  return trimmedText === '' ? undefined : trimmedText;
}

/** 받은 값 > 시각 (ISO 글이 아니거나 읽지 못하면 없음) */
export function toValidDate(value: unknown): Date | undefined {
  if (typeof value !== 'string' || value === '') return undefined;
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? undefined : date;
}

// 날짜만 있는 값 모양 (YYYY-MM-DD)
const CALENDAR_DATE_PATTERN = /^(\d{4})-(\d{2})-(\d{2})$/;

/** 받은 값 YYYY-MM-DD > 기기 시간대 그날 0시 (UTC 로 읽으면 시간대에 따라 하루 밀림, 모양이 다르면 없음) */
export function toLocalCalendarDate(value: unknown): Date | undefined {
  if (typeof value !== 'string') return undefined;
  const match = CALENDAR_DATE_PATTERN.exec(value);
  if (match === null) return undefined;
  return new Date(Number(match[1]), Number(match[2]) - 1, Number(match[3]));
}
