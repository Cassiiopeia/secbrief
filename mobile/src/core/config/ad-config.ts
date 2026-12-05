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

// 광고 경로 확인 전용 빌드 (CI 릴리스 실행 확인, #231): 서버 스위치 무시 · 테스트 광고 단위 · UMP 디버그 지역
// 스토어·테스터에게 가는 빌드에는 금지 (tests/config/ad-smoke-build.test.ts)
export const isAdSmokeBuild = process.env.EXPO_PUBLIC_IS_AD_SMOKE_BUILD === 'true';

// 확인 빌드 로그 문구: .github/scripts 의 *_ad_smoke_launch.sh 가 이 글자로 판정 (함께 바꿀 것)
export const AD_SMOKE_LOG_MARKERS = {
  buildStarted: '[ads smoke] build started',
  consentInfo: '[ads smoke] consent info',
  consentUpdateFailed: '[ads smoke] consent update failed',
  consentBlocked: '[ads smoke] consent blocked',
  trackingStatus: '[ads smoke] tracking status',
  trackingUnanswered: '[ads smoke] tracking unanswered',
  sdkInitialized: '[ads smoke] sdk initialized',
  prepareFailed: '[ads smoke] prepare failed',
  nativeAdRequested: '[ads smoke] native ad requested',
  nativeAdLoaded: '[ads smoke] native ad loaded',
  nativeLoadFailed: '[ads smoke] native load failed',
  nativeAdShown: '[ads smoke] native ad shown',
  nativeAdImpression: '[ads smoke] native ad impression',
  autoScroll: '[ads smoke] auto scroll',
} as const;

/** 소식 목록 네이티브 광고 단위: 개발·확인 빌드는 테스트 단위, 출시 빌드는 우리 단위 (없으면 undefined = 광고 없음) */
export function toFeedNativeAdUnitId(platform: string, isTestAdUnitBuild: boolean): string | undefined {
  if (platform !== 'android' && platform !== 'ios') return undefined;
  const adUnitId = (isTestAdUnitBuild ? TEST_NATIVE_AD_UNIT_IDS : FEED_NATIVE_AD_UNIT_IDS)[platform];
  return adUnitId === '' ? undefined : adUnitId;
}
