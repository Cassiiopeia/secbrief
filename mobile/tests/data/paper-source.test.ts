/**
 * 논문 API (#193): 요청 주소·쿼리, 응답 > 모델(분야 순서, 깨진 카드 버림, 상세, 트렌드), 오류 코드 그대로 (fetch 가짜)
 */
import { apiConfig } from '@/core/config/api-config';
import { INVALID_RESPONSE_ERROR_CODE } from '@/core/error/app-failure';
import { toPaperPage } from '@/data/mappers/paper-mapper';
import {
  fetchPaperDetail,
  fetchPaperDigestNotification,
  fetchPaperPage,
  fetchPaperTopics,
  fetchPaperTrend,
  savePaperDigestSettings,
} from '@/data/sources/paper-source';

import {
  DONE_PAPER_CARD_RESPONSE,
  DONE_PAPER_DETAIL_RESPONSE,
  EMPTY_PAPER_TREND_RESPONSE,
  PAPER_TOPICS_RESPONSE,
  PAPER_TREND_RESPONSE,
  PENDING_PAPER_CARD_RESPONSE,
} from '../support/paper-api-fixtures';

const fetchMock = jest.fn();

beforeEach(() => {
  fetchMock.mockReset();
  global.fetch = fetchMock as unknown as typeof fetch;
});

function respondWith(status: number, body: unknown) {
  fetchMock.mockResolvedValueOnce({ ok: status < 400, status, text: async () => JSON.stringify(body) });
}

test('분야 GET /api/v1/papers/topics: 표시 순서대로', async () => {
  respondWith(200, { data: PAPER_TOPICS_RESPONSE });
  const topics = await fetchPaperTopics();
  expect(fetchMock.mock.calls[0][0]).toBe(`${apiConfig.baseUrl}/api/v1/papers/topics`);
  expect(topics.map((topic) => topic.code)).toEqual(['AI_SECURITY', 'CRYPTOGRAPHY']);
});

test('목록 GET /api/v1/papers: 분야·커서를 쿼리로, 마지막 쪽이면 다음 커서 없음', async () => {
  respondWith(200, { data: { items: [DONE_PAPER_CARD_RESPONSE, PENDING_PAPER_CARD_RESPONSE], nextCursor: 'abc' } });
  const page = await fetchPaperPage('AI_SECURITY', 'cursor-1');
  expect(fetchMock.mock.calls[0][0]).toBe(`${apiConfig.baseUrl}/api/v1/papers?topicCode=AI_SECURITY&cursor=cursor-1`);
  expect(page.nextCursor).toBe('abc');
  expect(page.items[0]).toEqual(
    expect.objectContaining({ id: '101', translatedTitle: 'LLM 에이전트 대상 프롬프트 주입 공격', topicCode: 'AI_SECURITY', isSummaryPending: false }),
  );
  // null 은 없음으로
  expect(page.items[1]).toEqual(expect.objectContaining({ translatedTitle: undefined, oneLine: undefined, topicCode: undefined, isSummaryPending: true }));

  respondWith(200, { data: { items: [], nextCursor: null } });
  const lastPage = await fetchPaperPage(undefined);
  expect(fetchMock.mock.calls[1][0]).toBe(`${apiConfig.baseUrl}/api/v1/papers`);
  expect(lastPage).toEqual({ items: [], nextCursor: undefined });
});

test('목록: 필수 값(출판처 링크 http(s)·게시일·제목)이 깨진 카드만 버림', () => {
  const page = toPaperPage({
    items: [
      DONE_PAPER_CARD_RESPONSE,
      { ...DONE_PAPER_CARD_RESPONSE, id: 2, landingUrl: 'javascript:alert(1)' },
      { ...DONE_PAPER_CARD_RESPONSE, id: 3, publishedAt: 'not-a-date' },
      { ...DONE_PAPER_CARD_RESPONSE, id: 4, title: ' ' },
    ],
    nextCursor: null,
  });
  expect(page.items.map((card) => card.id)).toEqual(['101']);
});

test('깨진 커서는 서버 오류 코드 그대로 (INVALID_CURSOR)', async () => {
  respondWith(400, { errorCode: 'INVALID_CURSOR', message: '목록 위치가 바뀌었어요.' });
  await expect(fetchPaperPage(undefined, 'broken')).rejects.toMatchObject({ errorCode: 'INVALID_CURSOR' });
});

test('상세 GET /api/v1/papers/{id}: 핵심 3개·키워드·출판본·요약 상태', async () => {
  respondWith(200, { data: DONE_PAPER_DETAIL_RESPONSE });
  const detail = await fetchPaperDetail('101');
  expect(fetchMock.mock.calls[0][0]).toBe(`${apiConfig.baseUrl}/api/v1/papers/101`);
  expect(detail).toEqual(
    expect.objectContaining({
      summaryStatus: 'DONE',
      keyPoints: DONE_PAPER_DETAIL_RESPONSE.keyPoints,
      keywords: ['프롬프트 주입', 'LLM 에이전트'],
      authorCount: 5,
      doi: undefined,
      publishedVersion: { url: 'https://doi.org/10.1000/example', venueName: 'IEEE S&P 2026' },
    }),
  );
});

test('상세: 없거나 숨긴 논문은 RESOURCE_NOT_FOUND 그대로', async () => {
  respondWith(404, { errorCode: 'RESOURCE_NOT_FOUND', message: '찾지 못했어요.' });
  await expect(fetchPaperDetail('999')).rejects.toMatchObject({ errorCode: 'RESOURCE_NOT_FOUND' });
});

test('트렌드 GET /api/v1/papers/trends: 주를 주면 쿼리로, 날짜는 기기 시간대 그날', async () => {
  respondWith(200, { data: PAPER_TREND_RESPONSE });
  const trend = await fetchPaperTrend('2026-11-23');
  expect(fetchMock.mock.calls[0][0]).toBe(`${apiConfig.baseUrl}/api/v1/papers/trends?weekStartDate=2026-11-23`);
  expect(trend.weekStartDate?.getDate()).toBe(23);
  expect(trend.weekStartDateValue).toBe('2026-11-23');
  expect(trend.topics[1]).toEqual(expect.objectContaining({ topicCode: 'CRYPTOGRAPHY', trendSummary: undefined, representativePapers: [] }));
  expect(trend.availableWeekStartDates).toEqual(['2026-11-23', '2026-11-16']);
});

test('트렌드가 하나도 없으면 날짜 없음·빈 목록, 없는 주는 PAPER_TREND_NOT_FOUND', async () => {
  respondWith(200, { data: EMPTY_PAPER_TREND_RESPONSE });
  const trend = await fetchPaperTrend();
  expect(trend).toEqual(expect.objectContaining({ weekStartDate: undefined, weekStartDateValue: undefined, topics: [] }));

  respondWith(404, { errorCode: 'PAPER_TREND_NOT_FOUND', message: '그 주의 트렌드가 없어요.' });
  await expect(fetchPaperTrend('2020-01-06')).rejects.toMatchObject({ errorCode: 'PAPER_TREND_NOT_FOUND' });
});

test('묶음 설정 PUT /api/v1/push-devices/paper-digest: 본문 그대로, 서버 값·기기 행 여부', async () => {
  respondWith(200, {
    data: { cadence: 'OFF', topicCodes: [], dayOfWeek: 'MONDAY', deliveryTime: '09:00', timeZone: 'Asia/Seoul', isDeviceRegistered: false },
  });
  const saved = await savePaperDigestSettings({
    pushToken: 'ExponentPushToken[test]',
    platform: 'IOS',
    cadence: 'OFF',
    topicCodes: [],
    dayOfWeek: 'MONDAY',
    deliveryTime: '09:00',
    timeZone: 'Asia/Seoul',
  });
  const [requestUrl, requestInit] = fetchMock.mock.calls[0];
  expect(requestUrl).toBe(`${apiConfig.baseUrl}/api/v1/push-devices/paper-digest`);
  expect(requestInit.method).toBe('PUT');
  expect(JSON.parse(requestInit.body)).toEqual(expect.objectContaining({ pushToken: 'ExponentPushToken[test]', platform: 'IOS', cadence: 'OFF' }));
  expect(saved).toEqual({ settings: { cadence: 'OFF', topicCodes: [], dayOfWeek: 'MONDAY', deliveryTime: '09:00' }, isDeviceRegistered: false });
});

test('묶음 알림 상세 GET /api/v1/notifications/{id}: paperDigest 카드, 다른 종류(null)면 응답 오류', async () => {
  respondWith(200, { data: { id: 7, kind: 'PAPER_DIGEST', paperDigest: { paperCount: 1, papers: [DONE_PAPER_CARD_RESPONSE] } } });
  const digest = await fetchPaperDigestNotification('7');
  expect(fetchMock.mock.calls[0][0]).toBe(`${apiConfig.baseUrl}/api/v1/notifications/7`);
  expect(digest.paperCount).toBe(1);
  expect(digest.papers[0].id).toBe('101');

  respondWith(200, { data: { id: 8, kind: 'ALERT', paperDigest: null } });
  await expect(fetchPaperDigestNotification('8')).rejects.toMatchObject({ errorCode: INVALID_RESPONSE_ERROR_CODE });
});
