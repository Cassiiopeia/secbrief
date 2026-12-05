import type { AccountProvider, AppPlatform } from '@/data/models/account';

/**
 * 공급자 조회 실패 때 기본값 (#127 §3.6): iOS 는 Apple·Google (App Store 4.8), 그 밖은 Google 만 (Android Apple 은 서버 플래그로만 켬)
 */
export function toDefaultSignInProviders(platform: AppPlatform): AccountProvider[] {
  return platform === 'IOS' ? ['APPLE', 'GOOGLE'] : ['GOOGLE'];
}
