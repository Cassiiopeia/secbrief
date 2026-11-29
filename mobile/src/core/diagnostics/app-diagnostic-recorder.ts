/**
 * 앱 진단 기록 단일 지점 (메모리에만, 앱을 끄면 사라짐): 화면 이동 30, API 호출 50, 로그 200, JS 오류 10
 * 넣을 때 가리고 자름 > 모아 꺼낼 때는 그대로 (제보의 진단 정보)
 */
import { DiagnosticRingBuffer } from './diagnostic-ring-buffer';
import { MAXIMUM_ERROR_STACK_LENGTH, MAXIMUM_LOG_MESSAGE_LENGTH, toMaskedApiPath, toSafeDiagnosticText } from './diagnostic-text-masking';

// 링버퍼 상한 4개 (개수)
export const DIAGNOSTIC_CAPACITIES = { breadcrumbs: 30, apiCalls: 50, logs: 200, jsErrors: 10 } as const;

/** 화면 이동 1건: 시각(ISO), 경로 (쿼리 없음) */
export interface DiagnosticBreadcrumb {
  at: string;
  path: string;
}

/** API 호출 1건: 시각, 메서드, 경로(쿼리 가림), 상태(0 = 응답 없음), 소요 ms, 에러 코드, 요청 id */
export interface DiagnosticApiCall {
  at: string;
  method: string;
  path: string;
  status: number;
  durationMilliseconds: number;
  errorCode?: string;
  requestId: string;
}

export type DiagnosticLogLevel = 'info' | 'warn' | 'error';

export interface DiagnosticLog {
  at: string;
  level: DiagnosticLogLevel;
  message: string;
}

export interface DiagnosticJsError {
  at: string;
  name: string;
  message: string;
  stack: string;
  isFatal: boolean;
}

/** 모아 꺼낸 기록 4종 (오래된 것 > 최근 것) */
export interface DiagnosticRecords {
  breadcrumbs: DiagnosticBreadcrumb[];
  apiCalls: DiagnosticApiCall[];
  logs: DiagnosticLog[];
  jsErrors: DiagnosticJsError[];
}

const breadcrumbBuffer = new DiagnosticRingBuffer<DiagnosticBreadcrumb>(DIAGNOSTIC_CAPACITIES.breadcrumbs);
const apiCallBuffer = new DiagnosticRingBuffer<DiagnosticApiCall>(DIAGNOSTIC_CAPACITIES.apiCalls);
const logBuffer = new DiagnosticRingBuffer<DiagnosticLog>(DIAGNOSTIC_CAPACITIES.logs);
const jsErrorBuffer = new DiagnosticRingBuffer<DiagnosticJsError>(DIAGNOSTIC_CAPACITIES.jsErrors);

const nowIsoText = () => new Date().toISOString();

/** 화면 이동 (같은 경로가 이어지면 한 번만, 쿼리는 뺌) */
export function recordBreadcrumb(pathname: string): void {
  const path = toSafeDiagnosticText(pathname.split('?')[0], MAXIMUM_LOG_MESSAGE_LENGTH);
  const latestBreadcrumb = breadcrumbBuffer.toArray().at(-1);
  if (latestBreadcrumb?.path === path) return;
  breadcrumbBuffer.push({ at: nowIsoText(), path });
}

/** API 호출 요약 (요청 주소는 여기서 가림) */
export function recordApiCall(apiCall: Omit<DiagnosticApiCall, 'at' | 'path'> & { requestUrl: string }): void {
  const { requestUrl, ...apiCallSummary } = apiCall;
  apiCallBuffer.push({ ...apiCallSummary, at: nowIsoText(), path: toMaskedApiPath(requestUrl) });
}

/** 앱 로그 1줄 (console.warn·error 가로채기도 여기로) */
export function recordLog(level: DiagnosticLogLevel, message: string): void {
  logBuffer.push({ at: nowIsoText(), level, message: toSafeDiagnosticText(message) });
}

/** JS 오류 (전역 오류 처리기·화면 오류) */
export function recordJsError(error: unknown, isFatal: boolean): void {
  const errorObject = error instanceof Error ? error : new Error(String(error));
  jsErrorBuffer.push({
    at: nowIsoText(),
    name: toSafeDiagnosticText(errorObject.name),
    message: toSafeDiagnosticText(errorObject.message),
    stack: toSafeDiagnosticText(errorObject.stack ?? '', MAXIMUM_ERROR_STACK_LENGTH),
    isFatal,
  });
}

/** 지금까지 기록 사본 */
export function readDiagnosticRecords(): DiagnosticRecords {
  return {
    breadcrumbs: breadcrumbBuffer.toArray(),
    apiCalls: apiCallBuffer.toArray(),
    logs: logBuffer.toArray(),
    jsErrors: jsErrorBuffer.toArray(),
  };
}

/** 기록 비우기 (테스트) */
export function clearDiagnosticRecords(): void {
  breadcrumbBuffer.clear();
  apiCallBuffer.clear();
  logBuffer.clear();
  jsErrorBuffer.clear();
}
