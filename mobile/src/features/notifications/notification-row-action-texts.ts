import type { InterestTagKind } from '@/data/models/alert-interest';

/** 알림함 행 더보기 시트 문구 (#308) */
export const NOTIFICATION_ROW_ACTION_TEXTS = {
  moreAccessibilityLabel: (title: string) => `${title}, 더보기`,
  swipeLabel: '더보기',
  muteProductLabel: '이 제품 알림 끄기',
  muteInterestLabel: '이 관심 기술 알림 끄기',
  reduceLabel: '이런 알림 줄이기',
  markReadLabel: '읽음 표시',
  mutedMessage: '알림을 껐어요',
  undoLabel: '되돌리기',
  closeLabel: '닫기',
  linksLoadFailed: (errorCode: string) => `관심 기술을 불러오지 못했어요 (${errorCode})`,
} as const;

/** 연결 종류 > 끄기 문구: 제품은 제품, 분야·생태계는 관심 기술 */
export function toMuteInterestLabel(kind: InterestTagKind): string {
  return kind === 'PRODUCT' ? NOTIFICATION_ROW_ACTION_TEXTS.muteProductLabel : NOTIFICATION_ROW_ACTION_TEXTS.muteInterestLabel;
}
