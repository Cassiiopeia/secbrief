import { Platform } from 'react-native';

import type { AppPlatform } from '@/data/models/account';

/** 지금 실행 플랫폼 > 서버 platform 값 (ios IOS, android ANDROID, 그 밖 WEB) */
export function toAppPlatform(): AppPlatform {
  if (Platform.OS === 'ios') return 'IOS';
  return Platform.OS === 'android' ? 'ANDROID' : 'WEB';
}
