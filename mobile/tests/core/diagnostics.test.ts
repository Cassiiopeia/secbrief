/**
 * 제보 진단 기록 (#149): 링버퍼 상한, 가림 규칙(푸시 토큰·이메일·Bearer·긴 비밀값·검색어), 문구 길이 상한, 요청 id 모양
 */
import {
  DIAGNOSTIC_CAPACITIES,
  clearDiagnosticRecords,
  readDiagnosticRecords,
  recordApiCall,
  recordBreadcrumb,
  recordJsError,
  recordLog,
} from '@/core/diagnostics/app-diagnostic-recorder';
import { DiagnosticRingBuffer } from '@/core/diagnostics/diagnostic-ring-buffer';
import {
  MASKED_BEARER,
  MASKED_EMAIL,
  MASKED_PUSH_TOKEN,
  MASKED_SECRET,
  MAXIMUM_ERROR_STACK_LENGTH,
  MAXIMUM_LOG_MESSAGE_LENGTH,
  maskSensitiveText,
  toMaskedApiPath,
} from '@/core/diagnostics/diagnostic-text-masking';
import { createRequestId } from '@/core/diagnostics/request-id';

beforeEach(() => clearDiagnosticRecords());

test('링버퍼는 상한을 넘으면 오래된 것부터 버린다', () => {
  const ringBuffer = new DiagnosticRingBuffer<number>(3);
  [1, 2, 3, 4, 5].forEach((value) => ringBuffer.push(value));
  expect(ringBuffer.toArray()).toEqual([3, 4, 5]);
  expect(ringBuffer.size).toBe(3);
});

test('기록 4종은 각자 상한까지만 남는다 (화면 30, API 50, 로그 200, JS 오류 10)', () => {
  for (let index = 0; index < 500; index++) {
    recordBreadcrumb(`/articles/${index}`);
    recordApiCall({ requestUrl: `https://api.test/api/v1/articles/${index}`, method: 'GET', status: 200, durationMilliseconds: 5, requestId: `r-${index}` });
    recordLog('warn', `warn ${index}`);
    recordJsError(new Error(`error ${index}`), false);
  }
  const records = readDiagnosticRecords();
  expect(records.breadcrumbs).toHaveLength(DIAGNOSTIC_CAPACITIES.breadcrumbs);
  expect(records.apiCalls).toHaveLength(DIAGNOSTIC_CAPACITIES.apiCalls);
  expect(records.logs).toHaveLength(DIAGNOSTIC_CAPACITIES.logs);
  expect(records.jsErrors).toHaveLength(DIAGNOSTIC_CAPACITIES.jsErrors);
  expect(records.logs.at(-1)?.message).toBe('warn 499');
});

test('문구·스택은 길이 상한으로 자르고 같은 화면이 이어지면 한 번만 남긴다', () => {
  recordLog('error', 'x'.repeat(1000));
  const longStackError = new Error('boom');
  longStackError.stack = 'at frame\n'.repeat(1000);
  recordJsError(longStackError, true);
  recordBreadcrumb('/search?q=fortinet');
  recordBreadcrumb('/search');
  const records = readDiagnosticRecords();
  expect(records.logs[0].message.length).toBeLessThanOrEqual(MAXIMUM_LOG_MESSAGE_LENGTH);
  expect(records.jsErrors[0].stack.length).toBeLessThanOrEqual(MAXIMUM_ERROR_STACK_LENGTH);
  expect(records.jsErrors[0].isFatal).toBe(true);
  // 쿼리(검색어)는 빼고 경로만
  expect(records.breadcrumbs).toEqual([expect.objectContaining({ path: '/search' })]);
});

test('개인정보·비밀값 모양은 가린다 (요청 id 같은 UUID 는 남김)', () => {
  // 비밀 키 모양 시험값: 저장소 비밀값 검사에 걸리지 않게 실행 중에 조립
  const fakeSecretKey = ['sk', 'live', '0123456789abcdef0123456789abcdef'].join('_');
  const maskedText = maskSensitiveText(
    `token ExponentPushToken[abc123] mail me@example.com Bearer eyJabc.def key ${fakeSecretKey} id 3f2b8c1e-1111-4222-8333-944455556666`,
  );
  expect(maskedText).toContain(MASKED_PUSH_TOKEN);
  expect(maskedText).toContain(MASKED_EMAIL);
  expect(maskedText).toContain(MASKED_BEARER);
  expect(maskedText).toContain(MASKED_SECRET);
  expect(maskedText).not.toMatch(/abc123|me@example\.com|eyJabc|sk_live/);
  expect(maskedText).toContain('3f2b8c1e-1111-4222-8333-944455556666');
});

test('API 경로: 기본 주소를 빼고 검색어는 길이만, 비밀 키 값은 가린다', () => {
  expect(toMaskedApiPath('https://api.secbrief.test/api/v1/search?q=%ED%8F%AC%ED%8B%B0%EB%84%B7&size=20')).toBe('/api/v1/search?q=[length 3]&size=20');
  expect(toMaskedApiPath('https://api.test/api/v1/x?pushToken=ExponentPushToken%5Babc%5D&apiKey=zzz')).toBe('/api/v1/x?pushToken=[masked]&apiKey=[masked]');
  expect(toMaskedApiPath('https://api.test/api/v1/articles/1134')).toBe('/api/v1/articles/1134');
});

test('요청 id 는 서버가 받는 모양 (UUID v4, 영숫자·- 36자)', () => {
  const requestId = createRequestId();
  expect(requestId).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/);
  expect(createRequestId()).not.toBe(requestId);
});
