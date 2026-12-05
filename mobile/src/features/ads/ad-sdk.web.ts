import type { AdReadiness } from './ad-readiness-store';

/** 웹: 광고 없음 (AdMob 은 앱 전용) */
export async function prepareAdSdk(): Promise<AdReadiness> {
  return { canRequestAds: false, isPrivacyOptionsRequired: false };
}

export async function showAdPrivacyOptions(): Promise<void> {}
