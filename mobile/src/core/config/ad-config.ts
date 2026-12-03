/**
 * AdMob 광고 단위 ID 단일 원본 (#231): 개발 빌드는 Google 테스트 ID, 출시 빌드는 우리 광고 단위
 * 앱 ID 는 app.json 의 react-native-google-mobile-ads 플러그인 값 (빌드 때 네이티브 설정에 들어감, Android ~5586906464 · iOS ~2912194551)
 * 광고 단위 ID 는 비밀값이 아님 (앱 안에 그대로 들어감)
 */

/** 플랫폼별 광고 단위 ID */
export interface AdUnitIdByPlatform {
  android: string;
  ios: string;
}

// 소식 목록 네이티브 광고: AdMob(chancamera123, pub-2025665624324395) 광고 단위 secbrief-feed-native (네이티브 고급, 이미지만)
export const FEED_NATIVE_AD_UNIT_IDS: AdUnitIdByPlatform = {
  android: 'ca-app-pub-2025665624324395/8584604897',
  ios: 'ca-app-pub-2025665624324395/4397947878',
};

// Google 공식 네이티브 광고 테스트 단위 (developers.google.com/admob 테스트 광고 문서)
export const TEST_NATIVE_AD_UNIT_IDS: AdUnitIdByPlatform = {
  android: 'ca-app-pub-3940256099942544/2247696110',
  ios: 'ca-app-pub-3940256099942544/3986624511',
};

/** 소식 목록 네이티브 광고 단위: 개발 빌드는 테스트 단위, 출시 빌드는 우리 단위 (없으면 undefined = 광고 없음) */
export function toFeedNativeAdUnitId(platform: string, isDevelopmentBuild: boolean): string | undefined {
  if (platform !== 'android' && platform !== 'ios') return undefined;
  const adUnitId = (isDevelopmentBuild ? TEST_NATIVE_AD_UNIT_IDS : FEED_NATIVE_AD_UNIT_IDS)[platform];
  return adUnitId === '' ? undefined : adUnitId;
}
