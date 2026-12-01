import { requestTrackingPermissionsAsync } from 'expo-tracking-transparency';
import mobileAds, { AdsConsent, AdsConsentPrivacyOptionsRequirementStatus } from 'react-native-google-mobile-ads';
import { Platform } from 'react-native';

import type { AdReadiness } from './ad-readiness-store';

/**
 * 광고 SDK 시작 (#231): Google 동의(UMP: GDPR·미국 주법) > iOS 추적 허용 묻기(ATT) > SDK 시작
 * 동의로 광고를 부를 수 없으면 SDK 를 시작하지 않음. 실패는 호출부가 조용히 넘김
 */
export async function prepareAdSdk(): Promise<AdReadiness> {
  const consentInfo = await AdsConsent.gatherConsent();
  const isPrivacyOptionsRequired =
    consentInfo.privacyOptionsRequirementStatus === AdsConsentPrivacyOptionsRequirementStatus.REQUIRED;
  if (!consentInfo.canRequestAds) return { canRequestAds: false, isPrivacyOptionsRequired };
  // 허용하지 않아도 광고는 나옴 (맞춤이 아닌 광고)
  if (Platform.OS === 'ios') await requestTrackingPermissionsAsync();
  await mobileAds().initialize();
  return { canRequestAds: true, isPrivacyOptionsRequired };
}

/** 광고 개인정보 설정 다시 열기 (동의 바꾸기, 설정 화면 행) */
export async function showAdPrivacyOptions(): Promise<void> {
  await AdsConsent.showPrivacyOptionsForm();
}
