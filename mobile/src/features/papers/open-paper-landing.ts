import { Linking } from 'react-native';

import { showSbToast } from '@/design';

/** 공식 출판처·출판본 열기: 외부 브라우저 (유료 결제·구독 페이지도 그대로), 못 열면 알림 막대 */
export async function openPaperLanding(landingUrl: string): Promise<void> {
  try {
    await Linking.openURL(landingUrl);
  } catch {
    showSbToast('출판처 페이지를 열지 못했어요. 잠시 후 다시 시도해 주세요.');
  }
}
