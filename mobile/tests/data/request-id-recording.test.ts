/**
 * API 클라이언트 진단 (#149): 요청마다 X-Request-Id, 성공·실패 호출 요약 기록 (본문 없음, 쿼리 가림)
 */
import { clearDiagnosticRecords, readDiagnosticRecords } from '@/core/diagnostics/app-diagnostic-recorder';
import { REQUEST_ID_HEADER } from '@/core/diagnostics/request-id';
import { fetchApiData } from '@/data/sources/secbrief-api-client';

const fetchMock = jest.fn();

beforeEach(() => {
  fetchMock.mockReset();
  global.fetch = fetchMock as unknown as typeof fetch;
  clearDiagnosticRecords();
});

function mockFetchOnce(status: number, jsonBody: unknown) {
  fetchMock.mockResolvedValueOnce({ ok: status >= 200 && status < 300, status, text: async () => JSON.stringify(jsonBody) });
}

test('요청마다 새 요청 id 를 헤더로 보내고 같은 id 로 기록한다', async () => {
  mockFetchOnce(200, { data: 1 });
  mockFetchOnce(200, { data: 2 });
  await fetchApiData('/api/v1/today');
  await fetchApiData('/api/v1/search', { q: 'fortinet' });

  const sentRequestIds = fetchMock.mock.calls.map((call) => call[1].headers[REQUEST_ID_HEADER]);
  expect(sentRequestIds[0]).not.toBe(sentRequestIds[1]);
  const { apiCalls } = readDiagnosticRecords();
  expect(apiCalls.map((apiCall) => apiCall.requestId)).toEqual(sentRequestIds);
  expect(apiCalls[0]).toMatchObject({ method: 'GET', path: '/api/v1/today', status: 200 });
  // 검색어는 길이만
  expect(apiCalls[1].path).toBe('/api/v1/search?q=[length 8]');
});

test('서버 거절·연결 실패도 에러 코드와 함께 기록한다', async () => {
  mockFetchOnce(404, { errorCode: 'RESOURCE_NOT_FOUND', message: '없어요' });
  fetchMock.mockRejectedValueOnce(new TypeError('Network request failed'));
  await expect(fetchApiData('/api/v1/articles/9')).rejects.toMatchObject({ errorCode: 'RESOURCE_NOT_FOUND' });
  await expect(fetchApiData('/api/v1/articles/10')).rejects.toMatchObject({ errorCode: 'APP_NETWORK' });

  const { apiCalls } = readDiagnosticRecords();
  expect(apiCalls[0]).toMatchObject({ status: 404, errorCode: 'RESOURCE_NOT_FOUND' });
  expect(apiCalls[1]).toMatchObject({ status: 0, errorCode: 'APP_NETWORK' });
});
