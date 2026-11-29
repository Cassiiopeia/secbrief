/**
 * 진단 글 가리기·자르기 단일 지점: 푸시 토큰, 이메일, Bearer, 긴 비밀값 모양 > 가림 표시, 길이 상한
 * API 경로는 쿼리 값을 키 종류별로 가림 (검색어는 길이만)
 */

// 로그 1줄·오류 문구 최대 길이 (글자 수)
export const MAXIMUM_LOG_MESSAGE_LENGTH = 300;
// JS 오류 스택 최대 길이 (글자 수)
export const MAXIMUM_ERROR_STACK_LENGTH = 2000;
// 경로·쿼리 값 1개 최대 길이 (글자 수)
const MAXIMUM_PATH_LENGTH = 200;
const MAXIMUM_QUERY_VALUE_LENGTH = 40;
const TRUNCATION_MARK = '…';

const EXPO_PUSH_TOKEN_PATTERN = /Expo(nent)?PushToken\[[^\]]*\]/g;
const EMAIL_PATTERN = /[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}/g;
const BEARER_PATTERN = /bearer\s+[A-Za-z0-9._~+/=-]+/gi;
// 키·토큰처럼 보이는 긴 덩어리 (영숫자·-·_ 32자 이상, 요청 id 같은 UUID 36자는 하이픈 패턴이라 따로 살림)
const LONG_SECRET_PATTERN = /\b(?![0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\b)[A-Za-z0-9_-]{32,}\b/g;

export const MASKED_PUSH_TOKEN = 'ExponentPushToken[masked]';
export const MASKED_EMAIL = '[email masked]';
export const MASKED_BEARER = 'Bearer [masked]';
export const MASKED_SECRET = '[secret masked]';
export const MASKED_VALUE = '[masked]';

// 검색어 원문 대신 길이만 남기는 쿼리 키
const SEARCH_QUERY_KEYS = ['q', 'query', 'keyword', 'search'];
// 값 통째로 가리는 쿼리 키 (부분 일치)
const SECRET_QUERY_KEY_PARTS = ['token', 'key', 'secret', 'password', 'email', 'auth', 'session'];

/** 글 가리기: 푸시 토큰 > 이메일 > Bearer > 긴 비밀값 모양 */
export function maskSensitiveText(text: string): string {
  return text
    .replace(EXPO_PUSH_TOKEN_PATTERN, MASKED_PUSH_TOKEN)
    .replace(EMAIL_PATTERN, MASKED_EMAIL)
    .replace(BEARER_PATTERN, MASKED_BEARER)
    .replace(LONG_SECRET_PATTERN, MASKED_SECRET);
}

/** 길이 자르기 (넘으면 끝에 … ) */
export function truncateText(text: string, maximumLength: number): string {
  return text.length <= maximumLength ? text : `${text.slice(0, maximumLength - TRUNCATION_MARK.length)}${TRUNCATION_MARK}`;
}

/** 가리고 자르기 (로그·오류 문구 공통) */
export function toSafeDiagnosticText(text: string, maximumLength: number = MAXIMUM_LOG_MESSAGE_LENGTH): string {
  return truncateText(maskSensitiveText(text), maximumLength);
}

/**
 * API 경로 + 쿼리 > 남길 모양: 기본 주소는 뺌, 검색어는 [길이 N], 비밀 키는 [masked], 그 밖은 40자까지
 * 예: https://api/x/api/v1/search?q=fortinet&size=20 > /api/v1/search?q=[length 8]&size=20
 */
export function toMaskedApiPath(requestUrl: string): string {
  const pathStartIndex = requestUrl.indexOf('/api/');
  const pathAndQuery = pathStartIndex >= 0 ? requestUrl.slice(pathStartIndex) : requestUrl;
  const [path, queryString] = splitOnce(pathAndQuery, '?');
  const maskedPath = truncateText(maskSensitiveText(path), MAXIMUM_PATH_LENGTH);
  if (queryString === undefined || queryString.length === 0) return maskedPath;
  const maskedQuery = queryString
    .split('&')
    .filter((pair) => pair.length > 0)
    .map((pair) => {
      const [rawKey, rawValue = ''] = splitOnce(pair, '=');
      return `${rawKey}=${toMaskedQueryValue(rawKey.toLowerCase(), safeDecode(rawValue))}`;
    })
    .join('&');
  return `${maskedPath}?${maskedQuery}`;
}

function toMaskedQueryValue(lowerKey: string, value: string): string {
  if (SEARCH_QUERY_KEYS.includes(lowerKey)) return `[length ${value.length}]`;
  if (SECRET_QUERY_KEY_PARTS.some((part) => lowerKey.includes(part))) return MASKED_VALUE;
  return encodeURIComponent(truncateText(maskSensitiveText(value), MAXIMUM_QUERY_VALUE_LENGTH));
}

function splitOnce(text: string, separator: string): [string, string | undefined] {
  const separatorIndex = text.indexOf(separator);
  return separatorIndex < 0 ? [text, undefined] : [text.slice(0, separatorIndex), text.slice(separatorIndex + 1)];
}

// 잘못된 % 인코딩이면 원문 그대로
function safeDecode(value: string): string {
  try {
    return decodeURIComponent(value.replace(/\+/g, ' '));
  } catch {
    return value;
  }
}
