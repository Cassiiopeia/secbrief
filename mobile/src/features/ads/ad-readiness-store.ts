import { useSyncExternalStore } from 'react';

/** 광고 준비 상태: 동의·SDK 시작이 끝나 광고를 불러도 되는지, 광고 개인정보 설정 행을 보일지 */
export interface AdReadiness {
  canRequestAds: boolean;
  isPrivacyOptionsRequired: boolean;
}

const NOT_READY: AdReadiness = { canRequestAds: false, isPrivacyOptionsRequired: false };

// 앱 전체에서 하나 (광고 시작 효과가 한 번 채움)
let currentReadiness: AdReadiness = NOT_READY;
const listeners = new Set<() => void>();

/** 준비 상태 바꾸기 (광고 시작 효과만 부름) */
export function setAdReadiness(readiness: AdReadiness): void {
  currentReadiness = readiness;
  listeners.forEach((listener) => listener());
}

function subscribeAdReadiness(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

/** 광고 준비 상태 구독 */
export function useAdReadiness(): AdReadiness {
  return useSyncExternalStore(subscribeAdReadiness, () => currentReadiness, () => NOT_READY);
}
