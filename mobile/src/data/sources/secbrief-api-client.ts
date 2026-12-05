import { apiConfig, toApiAbsoluteUrl } from '@/core/config/api-config';
import { recordApiCall } from '@/core/diagnostics/app-diagnostic-recorder';
import { REQUEST_ID_HEADER, createRequestId } from '@/core/diagnostics/request-id';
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
// 로그인 토큰을 붙이는 경로 4종 (#127): 로그인·계정, 좋아요(필수), 기기 등록(있으면 계정 값으로)
// 기사 상세는 인증 선택: 로그인 중이면 토큰을 붙여 viewer 를 받음 (#240)
const AUTHENTICATED_PATH_PATTERNS = [/^\/api\/v1\/auth\//, /^\/api\/v1\/me(\/|$)/, /^\/api\/v1\/articles\/\d+(\/like)?$/, /^\/api\/v1\/push-devices(\/|$)/];

/** 로그인 토큰 꺼내기 (로그인 안 됨 > undefined). 계정 기능이 앱 시작 때 한 번 등록 */
export type ApiAuthTokenProvider = () => Promise<string | undefined>;
let authTokenProvider: ApiAuthTokenProvider = async () => undefined;

/** 로그인 토큰 꺼내는 함수 등록 (Firebase SDK 는 이 파일이 모름: 계층·테스트 분리) */
export function registerApiAuthTokenProvider(provider: ApiAuthTokenProvider): void {
  authTokenProvider = provider;
}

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
  return performRecordedRequest(toRequestUrl(path), { method: 'POST', headers: { Accept: 'application/json' } }, async (response) => {
    if (!response.ok) throw toServerFailure(response.status, await readJsonBody(response));
  });
}

/** 응답 본문 없는 요청 (PUT·POST·DELETE, 204 등 2xx 면 성공, 본문은 있을 때만 JSON): 실패는 AppFailure */
export async function sendApiRequestWithoutResponse(method: 'PUT' | 'POST' | 'DELETE', path: string, requestBody?: unknown): Promise<void> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (requestBody !== undefined) headers['Content-Type'] = 'application/json';
  const requestInit: RequestInit = { method, headers, body: requestBody === undefined ? undefined : JSON.stringify(requestBody) };
  return performRecordedRequest(toRequestUrl(path), requestInit, async (response) => {
    if (!response.ok) throw toServerFailure(response.status, await readJsonBody(response));
  });
}

/** 서버 삭제 (DELETE, 본문 선택) > 응답 {data} */
export async function deleteApiData<T>(path: string, requestBody?: unknown): Promise<T> {
  return requestApiData<T>(toRequestUrl(path), {
    method: 'DELETE',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: requestBody === undefined ? undefined : JSON.stringify(requestBody),
  });
}

/** 바뀐 경우만 받는 조회 결과: 바뀌지 않음(304) 또는 새 값 + 새 ETag */
export type ApiDataIfChanged<T> = { isNotModified: true } | { isNotModified: false; responseData: T; entityTag?: string };

// HTTP 304 Not Modified (If-None-Match 와 같은 ETag)
const NOT_MODIFIED_STATUS = 304;

/** 서버 조회 (GET, ETag): 가진 버전을 If-None-Match 로 보내 304 면 그대로, 아니면 새 값과 ETag */
export async function fetchApiDataIfChanged<T>(path: string, entityTag?: string): Promise<ApiDataIfChanged<T>> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (entityTag !== undefined && entityTag.length > 0) headers['If-None-Match'] = entityTag;
  return performRecordedRequest(toRequestUrl(path), { headers }, async (response) => {
    if (response.status === NOT_MODIFIED_STATUS) return { isNotModified: true };
    const responseData = await toApiData<T>(response);
    return { isNotModified: false, responseData, entityTag: response.headers.get('ETag') ?? undefined };
  });
}

/** 파일 올리기 (POST multipart): 글자·파일 칸 > 공통 요청 (Content-Type 은 fetch 가 경계값과 함께 붙임) */
export async function postMultipartApiData<T>(path: string, formData: FormData, timeoutMilliseconds: number): Promise<T> {
  return performRecordedRequest(
    toRequestUrl(path),
    { method: 'POST', headers: { Accept: 'application/json' }, body: formData },
    (response) => toApiData<T>(response),
    timeoutMilliseconds,
  );
}

/** 웹 파일 칸: 기기 파일 주소(blob:, data:) > Blob (fetch 는 이 파일에서만 부름) */
export async function readLocalFileAsBlob(fileUri: string): Promise<Blob> {
  return (await fetch(fileUri)).blob();
}

/**
 * 서버 요청 공통 (앱의 유일한 외부 통신): 요청 id·진단 기록 > 시간 제한 요청 > {data} 꺼내기
 * 실패 변환 5종: 시간 초과, 네트워크, 응답 읽기 실패, 서버 오류 본문, 본문 없는 HTTP 오류 > AppFailure
 */
async function requestApiData<T>(requestUrl: string, requestInit: RequestInit): Promise<T> {
  return performRecordedRequest(requestUrl, requestInit, (response) => toApiData<T>(response));
}

/**
 * 기록되는 요청 (#149): 요청 id 헤더 > 시간 제한 요청 > 응답 해석 > 진단 기록 1건 (성공·실패 공통)
 * 기록은 메서드·가린 경로·상태·소요 ms·에러 코드·요청 id 만 (본문은 남기지 않음)
 */
async function performRecordedRequest<R>(
  requestUrl: string,
  requestInit: RequestInit,
  toParsedResponse: (response: Response) => Promise<R>,
  timeoutMilliseconds: number = apiConfig.requestTimeoutMilliseconds,
): Promise<R> {
  const requestId = createRequestId();
  const startedAt = Date.now();
  let status = 0;
  try {
    // 로그인 경로만 토큰을 기다림 (그 밖의 요청은 바로 보냄)
    const authorizedRequestInit = isAuthenticatedPath(requestUrl) ? await withAuthorizationHeader(requestInit) : requestInit;
    const response = await sendRequest(requestUrl, withRequestIdHeader(authorizedRequestInit, requestId), timeoutMilliseconds);
    status = response.status;
    const parsedResponse = await toParsedResponse(response);
    recordApiCall({ requestUrl, method: requestInit.method ?? 'GET', status, durationMilliseconds: Date.now() - startedAt, requestId });
    return parsedResponse;
  } catch (error) {
    const errorCode = error instanceof AppFailure ? error.errorCode : undefined;
    recordApiCall({ requestUrl, method: requestInit.method ?? 'GET', status, durationMilliseconds: Date.now() - startedAt, errorCode, requestId });
    throw error;
  }
}

function isAuthenticatedPath(requestUrl: string): boolean {
  const path = toPathOnly(requestUrl);
  return AUTHENTICATED_PATH_PATTERNS.some((pattern) => pattern.test(path));
}

/** 토큰 헤더 (토큰이 없거나 꺼내기 실패면 그대로: 서버가 401 로 판단) */
async function withAuthorizationHeader(requestInit: RequestInit): Promise<RequestInit> {
  const idToken = await authTokenProvider().catch(() => undefined);
  if (idToken === undefined) return requestInit;
  return { ...requestInit, headers: { ...(requestInit.headers as Record<string, string> | undefined), Authorization: `Bearer ${idToken}` } };
}

// 절대 주소 > 경로 (쿼리 제외)
function toPathOnly(requestUrl: string): string {
  const withoutOrigin = requestUrl.replace(/^[a-z]+:\/\/[^/]+/i, '');
  return withoutOrigin.split('?')[0];
}

function withRequestIdHeader(requestInit: RequestInit, requestId: string): RequestInit {
  return { ...requestInit, headers: { ...(requestInit.headers as Record<string, string> | undefined), [REQUEST_ID_HEADER]: requestId } };
}

// 시간 제한 요청 (시간 초과·네트워크 실패 > AppFailure)
async function sendRequest(requestUrl: string, requestInit: RequestInit, timeoutMilliseconds: number): Promise<Response> {
  const abortController = new AbortController();
  const timeoutHandle = setTimeout(() => abortController.abort(), timeoutMilliseconds);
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
