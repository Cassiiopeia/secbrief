import { apiConfig, toApiAbsoluteUrl } from '@/core/config/api-config';
import {
  AppFailure,
  INVALID_RESPONSE_ERROR_CODE,
  NETWORK_ERROR_CODE,
  TIMEOUT_ERROR_CODE,
} from '@/core/error/app-failure';

import { isObject } from '../mappers/unknown-value-guards';

/** 쿼리 값: undefined 는 주소에서 뺌 */
export type ApiQueryParameters = Record<string, string | undefined>;

// 서버 실패 응답 본문 형태 (GlobalExceptionHandler > ErrorResponse)
interface ApiErrorBody {
  errorCode: string;
  message: string;
}

// 오류 본문이 없는 HTTP 실패 코드 접두사 (예: HTTP_502)
const HTTP_ERROR_CODE_PREFIX = 'HTTP_';

/** 서버 조회 (GET): 주소 조립 > 공통 요청 */
export async function fetchApiData<T>(path: string, queryParameters?: ApiQueryParameters): Promise<T> {
  return requestApiData<T>(toRequestUrl(path, queryParameters), { headers: { Accept: 'application/json' } });
}

/** 서버 저장 (PUT): JSON 본문 > 공통 요청 */
export async function putApiData<T>(path: string, requestBody: unknown): Promise<T> {
  return requestApiData<T>(toRequestUrl(path), {
    method: 'PUT',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify(requestBody),
  });
}

/** 서버 계산 요청 (POST): JSON 본문 > 공통 요청 */
export async function postApiData<T>(path: string, requestBody: unknown): Promise<T> {
  return requestApiData<T>(toRequestUrl(path), {
    method: 'POST',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify(requestBody),
  });
}

/** 서버 기록 요청 (POST, 본문·응답 본문 없음, 204 등 2xx 면 성공): 실패는 AppFailure */
export async function postApiWithoutBody(path: string): Promise<void> {
  const response = await sendRequest(toRequestUrl(path), { method: 'POST', headers: { Accept: 'application/json' } });
  if (!response.ok) throw toServerFailure(response.status, await readJsonBody(response));
}

/** 바뀐 경우만 받는 조회 결과: 바뀌지 않음(304) 또는 새 값 + 새 ETag */
export type ApiDataIfChanged<T> = { isNotModified: true } | { isNotModified: false; responseData: T; entityTag?: string };

// HTTP 304 Not Modified (If-None-Match 와 같은 ETag)
const NOT_MODIFIED_STATUS = 304;

/** 서버 조회 (GET, ETag): 가진 버전을 If-None-Match 로 보내 304 면 그대로, 아니면 새 값과 ETag */
export async function fetchApiDataIfChanged<T>(path: string, entityTag?: string): Promise<ApiDataIfChanged<T>> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (entityTag !== undefined && entityTag.length > 0) headers['If-None-Match'] = entityTag;
  const response = await sendRequest(toRequestUrl(path), { headers });
  if (response.status === NOT_MODIFIED_STATUS) return { isNotModified: true };
  const responseData = await toApiData<T>(response);
  return { isNotModified: false, responseData, entityTag: response.headers.get('ETag') ?? undefined };
}

/**
 * 서버 요청 공통 (앱의 유일한 외부 통신): 시간 제한 요청 > {data} 꺼내기
 * 실패 변환 5종: 시간 초과, 네트워크, 응답 읽기 실패, 서버 오류 본문, 본문 없는 HTTP 오류 > AppFailure
 */
async function requestApiData<T>(requestUrl: string, requestInit: RequestInit): Promise<T> {
  return toApiData<T>(await sendRequest(requestUrl, requestInit));
}

// 시간 제한 요청 (시간 초과·네트워크 실패 > AppFailure)
async function sendRequest(requestUrl: string, requestInit: RequestInit): Promise<Response> {
  const abortController = new AbortController();
  const timeoutHandle = setTimeout(() => abortController.abort(), apiConfig.requestTimeoutMilliseconds);
  let response: Response;
  try {
    response = await fetch(requestUrl, { ...requestInit, signal: abortController.signal });
  } catch {
    throw abortController.signal.aborted
      ? new AppFailure(TIMEOUT_ERROR_CODE, '응답이 늦어요. 잠시 후 다시 시도해 주세요.')
      : new AppFailure(NETWORK_ERROR_CODE, '인터넷 연결을 확인해 주세요.');
  } finally {
    clearTimeout(timeoutHandle); // (성공·실패 공통)
  }
  return response;
}

// 응답 > {data} (서버 오류 본문·HTTP 오류·data 없음 > AppFailure)
async function toApiData<T>(response: Response): Promise<T> {
  const body = await readJsonBody(response);
  if (!response.ok) throw toServerFailure(response.status, body);
  if (!isObject(body) || !('data' in body) || body.data === undefined || body.data === null) {
    throw toInvalidResponseFailure();
  }
  return body.data as T;
}

/** 기본 주소 + 경로 + 쿼리 (undefined 값은 뺌) */
function toRequestUrl(path: string, queryParameters?: ApiQueryParameters): string {
  const definedEntries = Object.entries(queryParameters ?? {}).filter(
    (entry): entry is [string, string] => entry[1] !== undefined,
  );
  const queryString = new URLSearchParams(definedEntries).toString();
  return `${toApiAbsoluteUrl(path)}${queryString ? `?${queryString}` : ''}`;
}

// 본문 JSON 읽기 (빈 본문·JSON 아님 > undefined)
async function readJsonBody(response: Response): Promise<unknown> {
  try {
    const text = await response.text();
    return text ? JSON.parse(text) : undefined;
  } catch {
    return undefined;
  }
}

// 오류 본문이 있으면 서버 코드·문구 그대로, 없으면 HTTP_상태
function toServerFailure(status: number, body: unknown): AppFailure {
  if (isApiErrorBody(body)) return new AppFailure(body.errorCode, body.message);
  return new AppFailure(`${HTTP_ERROR_CODE_PREFIX}${status}`, '서버에 문제가 생겼어요.');
}

function toInvalidResponseFailure(): AppFailure {
  return new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
}

function isApiErrorBody(body: unknown): body is ApiErrorBody {
  return isObject(body) && typeof body.errorCode === 'string' && typeof body.message === 'string';
}
