/**
 * 평점 요청 (#345): 조건·빈도 제한, 목록 복귀 판정, 실행 흐름(한 실행 1번)
 */
import AsyncStorage from '@react-native-async-storage/async-storage';

import { clearDiagnosticRecords, recordJsError } from '@/core/diagnostics/app-diagnostic-recorder';
import { isStoreReviewAvailable, requestStoreReview } from '@/data/sources/device-store-review-client';
import { isReturnFromArticle, shouldRequestStoreReview, type StoreReviewSignals } from '@/features/store-review/store-review-decision';
import { rememberFirstOpenedOn, requestStoreReviewIfEligible, resetStoreReviewSessionForTest } from '@/features/store-review/store-review-service';

jest.mock('@react-native-async-storage/async-storage', () =>
  jest.requireActual('@react-native-async-storage/async-storage/jest/async-storage-mock'),
);
jest.mock('@/data/sources/device-store-review-client', () => ({
  isStoreReviewAvailable: jest.fn(async () => true),
  requestStoreReview: jest.fn(async () => undefined),
}));
jest.mock('@/core/config/app-info', () => ({ appInfo: { version: '0.22.0' } }));

const ELIGIBLE: StoreReviewSignals = {
  today: '2026-12-10',
  firstOpenedOn: '2026-12-07',
  readArticleCount: 5,
  appVersion: '0.22.0',
  hasSessionError: false,
};
const NOW = new Date('2026-12-10T03:00:00.000Z');

describe('shouldRequestStoreReview', () => {
  it('조건을 모두 채우면 요청', () => {
    expect(shouldRequestStoreReview(ELIGIBLE)).toBe(true);
  });

  it.each<[string, Partial<StoreReviewSignals>]>([
    ['첫 실행 3일 미만', { firstOpenedOn: '2026-12-08' }],
    ['첫 실행 날짜 없음', { firstOpenedOn: undefined }],
    ['기사 5개 미만', { readArticleCount: 4 }],
    ['이번 실행에 오류', { hasSessionError: true }],
    ['같은 버전에서 이미 요청', { lastRequest: { requestedOn: '2026-01-01', appVersion: '0.22.0' } }],
    ['지난 요청 뒤 120일 미만', { lastRequest: { requestedOn: '2026-11-01', appVersion: '0.21.0' } }],
  ])('%s > 요청 안 함', (_name, change) => {
    expect(shouldRequestStoreReview({ ...ELIGIBLE, ...change })).toBe(false);
  });

  it('새 버전 + 120일 지남 > 다시 요청', () => {
    expect(shouldRequestStoreReview({ ...ELIGIBLE, lastRequest: { requestedOn: '2026-08-12', appVersion: '0.21.0' } })).toBe(true);
  });
});

describe('isReturnFromArticle', () => {
  it('기사 > 목록만 해당', () => {
    expect(isReturnFromArticle('/articles/1', '/news')).toBe(true);
    expect(isReturnFromArticle('/articles/1', '/browse/topic-x')).toBe(true);
    expect(isReturnFromArticle('/articles/1', '/articles/2')).toBe(false);
    expect(isReturnFromArticle('/news', '/')).toBe(false);
  });
});

describe('requestStoreReviewIfEligible', () => {
  beforeEach(async () => {
    jest.clearAllMocks();
    clearDiagnosticRecords();
    resetStoreReviewSessionForTest();
    await AsyncStorage.clear();
    await AsyncStorage.setItem('secbrief.firstOpenedOn', JSON.stringify('2026-12-01'));
    await AsyncStorage.setItem('secbrief.readArticleIds', JSON.stringify(['1', '2', '3', '4', '5']));
  });

  it('한 번 요청하고 기록, 같은 실행에서는 다시 안 함', async () => {
    await requestStoreReviewIfEligible(NOW);
    await requestStoreReviewIfEligible(NOW);
    expect(requestStoreReview).toHaveBeenCalledTimes(1);
    expect(await AsyncStorage.getItem('secbrief.storeReviewRequest')).toBe(
      JSON.stringify({ requestedOn: '2026-12-10', appVersion: '0.22.0' }),
    );
  });

  it('첫 실행 날짜는 처음 한 번만 저장, 3일 뒤 요청', async () => {
    await AsyncStorage.removeItem('secbrief.firstOpenedOn');
    await rememberFirstOpenedOn(new Date('2026-12-07T03:00:00.000Z'));
    await rememberFirstOpenedOn(NOW);
    await requestStoreReviewIfEligible(NOW);
    expect(requestStoreReview).toHaveBeenCalledTimes(1);
  });

  it('JS 오류가 있었으면 요청 안 함', async () => {
    recordJsError(new Error('boom'), false);
    await requestStoreReviewIfEligible(NOW);
    expect(requestStoreReview).not.toHaveBeenCalled();
  });

  it('창을 쓸 수 없으면 기록도 남기지 않음', async () => {
    jest.mocked(isStoreReviewAvailable).mockResolvedValueOnce(false);
    await requestStoreReviewIfEligible(NOW);
    expect(requestStoreReview).not.toHaveBeenCalled();
    expect(await AsyncStorage.getItem('secbrief.storeReviewRequest')).toBeNull();
  });
});
