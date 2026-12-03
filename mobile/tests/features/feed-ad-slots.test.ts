/**
 * 광고 (#231): 소식 목록 광고 자리(6건 뒤 첫 광고, 15건 간격, 최대 3개), 광고 단위 ID 고르기(개발 = 테스트 단위)
 */
import { FEED_NATIVE_AD_UNIT_IDS, TEST_NATIVE_AD_UNIT_IDS, toFeedNativeAdUnitId } from '@/core/config/ad-config';
import { FEED_AD_MAXIMUM_COUNT, toFeedCellsWithAds } from '@/features/ads/feed-ad-slots';
import { toFeedNativeAdView } from '@/features/ads/feed-native-ad-view';

const toItems = (count: number) => Array.from({ length: count }, (_, itemIndex) => `article-${itemIndex}`);
const toAdPositions = (count: number) =>
  toFeedCellsWithAds(toItems(count), true).flatMap((cell, cellIndex) => (cell.kind === 'ad' ? [cellIndex] : []));

test('광고를 끄면 소식만', () => {
  expect(toFeedCellsWithAds(toItems(40), false).every((cell) => cell.kind === 'item')).toBe(true);
});
test('앞 6건 안에는 광고 없음', () => {
  expect(toAdPositions(5)).toEqual([]);
});
test('6건 뒤 첫 광고, 그 뒤 15건마다', () => {
  // 칸 번호: 소식 6개 뒤(6), 소식 21개 뒤(21 + 광고 1 = 22)
  expect(toAdPositions(21)).toEqual([6, 22]);
});
test('목록 하나에 최대 3개', () => {
  expect(toAdPositions(200)).toHaveLength(FEED_AD_MAXIMUM_COUNT);
});
test('소식 순서와 번호는 그대로', () => {
  const itemCells = toFeedCellsWithAds(toItems(30), true).filter((cell) => cell.kind === 'item');
  expect(itemCells.map((cell) => (cell.kind === 'item' ? cell.itemIndex : -1))).toEqual(toItems(30).map((_, itemIndex) => itemIndex));
});

test('개발 빌드는 Google 테스트 광고 단위', () => {
  expect(toFeedNativeAdUnitId('android', true)).toBe(TEST_NATIVE_AD_UNIT_IDS.android);
  expect(toFeedNativeAdUnitId('ios', true)).toBe(TEST_NATIVE_AD_UNIT_IDS.ios);
});
test('출시 빌드는 우리 광고 단위 (비어 있으면 광고 없음), 웹은 광고 없음', () => {
  const expectedAndroid = FEED_NATIVE_AD_UNIT_IDS.android === '' ? undefined : FEED_NATIVE_AD_UNIT_IDS.android;
  expect(toFeedNativeAdUnitId('android', false)).toBe(expectedAndroid);
  expect(toFeedNativeAdUnitId('web', true)).toBeUndefined();
});
test('출시용 광고 단위에 테스트 단위를 넣지 않는다', () => {
  expect(Object.values(FEED_NATIVE_AD_UNIT_IDS).some((adUnitId) => adUnitId.startsWith('ca-app-pub-3940256099942544/'))).toBe(false);
});

test('app.json 광고 앱 ID 는 Google 샘플이 아니라 우리 게시자, 광고 단위와 같은 게시자', () => {
  const appConfig = require('../../app.json') as { expo: { plugins: unknown[] } };
  const adPlugin = appConfig.expo.plugins.find(
    (plugin): plugin is [string, { androidAppId: string; iosAppId: string }] =>
      Array.isArray(plugin) && plugin[0] === 'react-native-google-mobile-ads',
  );
  const appIds = [adPlugin?.[1].androidAppId, adPlugin?.[1].iosAppId];
  const publisherIds = appIds.map((appId) => appId?.split('~')[0]);
  expect(publisherIds.every((publisherId) => publisherId !== 'ca-app-pub-3940256099942544')).toBe(true);
  expect(Object.values(FEED_NATIVE_AD_UNIT_IDS).every((adUnitId) => publisherIds.includes(adUnitId.split('/')[0]))).toBe(true);
});

describe('네이티브 광고 칸 표시 내용 (정책 6329638: 아이콘은 있으면 필수, 대표 이미지는 필수 아님)', () => {
  const assets = { headline: '보안 점검 도구', body: '무료로 시작해요', callToAction: '설치', advertiser: 'ACME', icon: { url: 'https://example.com/icon.png' } };
  test('아이콘이 있으면 그림', () => {
    expect(toFeedNativeAdView(assets).iconUrl).toBe('https://example.com/icon.png');
  });
  test('아이콘·광고주·설명이 없거나 비면 그 줄을 그리지 않음', () => {
    const view = toFeedNativeAdView({ ...assets, icon: null, advertiser: null, body: '  ' });
    expect(view).toEqual({ headline: '보안 점검 도구', iconUrl: undefined, advertiser: undefined, body: undefined, callToAction: '설치' });
  });
});
