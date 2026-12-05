import { requestTrackingPermissionsAsync } from 'expo-tracking-transparency';
import mobileAds, {
  AdsConsent,
  AdsConsentDebugGeography,
  type AdsConsentInfo,
  AdsConsentPrivacyOptionsRequirementStatus,
  TestDeviceIds,
} from 'react-native-google-mobile-ads';
import { Platform } from 'react-native';

import { AD_SMOKE_LOG_MARKERS, isAdSmokeBuild } from '@/core/config/ad-config';

import type { AdReadiness } from './ad-readiness-store';
import { logAdSmoke } from './ad-smoke-log';

// 확인 빌드: 추적 허용 창에 답이 없을 때 기다리는 시간 (밀리초)
const AD_SMOKE_TRACKING_WAIT_MILLISECONDS = 15_000;

/**
 * 광고 SDK 시작 (#231): Google 동의(UMP: GDPR·미국 주법) > iOS 추적 허용 묻기(ATT) > SDK 시작
 * 동의로 광고를 부를 수 없으면 SDK 를 시작하지 않음. 실패는 호출부가 조용히 넘김
 */
export async function prepareAdSdk(): Promise<AdReadiness> {
  const consentInfo = isAdSmokeBuild ? await gatherAdSmokeConsent() : await AdsConsent.gatherConsent();
  const isPrivacyOptionsRequired =
    consentInfo.privacyOptionsRequirementStatus === AdsConsentPrivacyOptionsRequirementStatus.REQUIRED;
  if (!consentInfo.canRequestAds) {
    logAdSmoke(AD_SMOKE_LOG_MARKERS.consentBlocked, consentInfo);
    return { canRequestAds: false, isPrivacyOptionsRequired };
  }
  // 허용하지 않아도 광고는 나옴 (맞춤이 아닌 광고)
  if (Platform.OS === 'ios') await (isAdSmokeBuild ? requestAdSmokeTracking() : requestTrackingPermissionsAsync());
  await mobileAds().initialize();
  logAdSmoke(AD_SMOKE_LOG_MARKERS.sdkInitialized);
  return { canRequestAds: true, isPrivacyOptionsRequired };
}

/**
 * 확인 빌드 동의: 에뮬레이터·시뮬레이터를 테스트 기기로, EEA 밖 지역(OTHER)으로 갱신 > 결과 로그
 * 갱신 실패 > 실패 내용·저장된 동의 정보 로그 > 그 정보의 canRequestAds 로 판단 (false 면 광고 없음 = 확인 실패)
 */
async function gatherAdSmokeConsent(): Promise<AdsConsentInfo> {
  try {
    const consentInfo = await AdsConsent.gatherConsent({
      debugGeography: AdsConsentDebugGeography.OTHER,
      testDeviceIdentifiers: [TestDeviceIds.EMULATOR],
    });
    logAdSmoke(AD_SMOKE_LOG_MARKERS.consentInfo, consentInfo);
    return consentInfo;
  } catch (error: unknown) {
    logAdSmoke(AD_SMOKE_LOG_MARKERS.consentUpdateFailed, error);
    const storedConsentInfo = await AdsConsent.getConsentInfo();
    logAdSmoke(AD_SMOKE_LOG_MARKERS.consentInfo, storedConsentInfo);
    return storedConsentInfo;
  }
}

/** 확인 빌드 추적 허용 묻기: 실제 요청 그대로, 시뮬레이터에 창이 남아 답이 없으면 기록만 하고 계속 */
async function requestAdSmokeTracking(): Promise<void> {
  let unansweredTimer: ReturnType<typeof setTimeout> | undefined;
  const unanswered = new Promise<undefined>((resolve) => {
    unansweredTimer = setTimeout(() => resolve(undefined), AD_SMOKE_TRACKING_WAIT_MILLISECONDS);
  });
  const permission = await Promise.race([requestTrackingPermissionsAsync(), unanswered]);
  clearTimeout(unansweredTimer);
  if (permission === undefined) logAdSmoke(AD_SMOKE_LOG_MARKERS.trackingUnanswered);
  else logAdSmoke(AD_SMOKE_LOG_MARKERS.trackingStatus, permission.status);
}

/** 광고 개인정보 설정 다시 열기 (동의 바꾸기, 설정 화면 행) */
export async function showAdPrivacyOptions(): Promise<void> {
  await AdsConsent.showPrivacyOptionsForm();
}
