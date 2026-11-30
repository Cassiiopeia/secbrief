import type { NotificationFeedbackResult } from '@/data/models/notification-feedback';

import { ALERT_CATEGORY_TEXTS } from './alert-category-texts';

/** 알림 피드백 문구 단일 원본 (#165): 상세 아래 줄, 알림함 행 버튼, 시트, 알림 막대 */
export const NOTIFICATION_FEEDBACK_TEXTS = {
  barTitle: '이 알림이 도움이 됐나요?',
  helpfulLabel: '도움됐어요',
  notRelevantLabel: '관련 없어요',
  helpfulSavedMessage: '알려 줘서 고마워요',
  inboxButtonAccessibilityLabel: (title: string) => `${title}, 관련 없어요 알리기`,
  reasonSheetTitle: '어떤 점이 관련 없었나요?',
  resultSheetTitle: '알려 줘서 고마워요',
  closeLabel: '닫기',
  doneLabel: '다 했어요',
  reasonsLoadFailed: (errorCode: string) => `사유를 불러오지 못했어요 (${errorCode})`,
  retryLabel: '다시 불러오기',
  openSettingsLabel: '알림 설정 열기',
} as const;

/** 저장 실패 알림 막대 (에러 코드 함께) */
export function toFeedbackFailedMessage(errorCode: string): string {
  return `피드백을 보내지 못했어요. 다시 눌러 주세요 (${errorCode})`;
}

/**
 * 결과 시트 안내: 관심 기술로 왔으면 끄는 방법(subscribedLinkCount: 그중 지금 받는 중인 수, 0 이면 끈 뒤 문구), 관심 기술 밖 종류면 그 종류 이름 + 알림 설정, 둘 다 없으면 쓰는 곳만
 * hasSettingsButton: 알림 설정 열기 버튼을 보일지
 */
export function toFeedbackResultGuide(
  result: NotificationFeedbackResult,
  subscribedLinkCount: number,
): {
  message: string;
  hasSettingsButton: boolean;
} {
  if (result.interestLinks.length > 0) {
    // 알약을 눌러 모두 끄면 끈 뒤 문구
    return {
      message:
        subscribedLinkCount > 0
          ? '이 관심 기술 때문에 알림이 왔어요. 끄면 이 기술 소식은 더 알려 드리지 않아요.'
          : '관심 기술 알림을 껐어요. 이 기술 소식은 더 알려 드리지 않아요.',
      hasSettingsButton: false,
    };
  }
  if (result.alertCategories.length > 0) {
    const categoryNames = result.alertCategories.map((category) => ALERT_CATEGORY_TEXTS[category].title).join(', ');
    return {
      message: `${categoryNames} 알림이라 왔어요. 알림 설정에서 끌 수 있어요.`,
      hasSettingsButton: true,
    };
  }
  return {
    message: '받은 의견은 알림을 고치는 데 써요.',
    hasSettingsButton: false,
  };
}
