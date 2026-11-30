import type { AlertCategory } from './alert-category';
import { type AlertInterests, type InterestTag, hasAlertInterest, toInterestsWithTag } from './alert-interest';

/** 알림 피드백 종류 2개 (서버 NotificationFeedbackKind 이름 그대로, #165): 도움됐어요, 관련 없어요(사유 필수) */
export type NotificationFeedbackKind = 'HELPFUL' | 'NOT_RELEVANT';

/** 관련 없어요 사유 1개 (서버 데이터, 앱은 순서·글자 그대로 보임) */
export interface NotificationFeedbackReason {
  code: string;
  label: string;
}

/** 피드백 보낼 값: 종류 + 사유 code(관련 없어요만) + 기기 토큰(있을 때만, 기기 단위로 1번만 셈) */
export interface NotificationFeedbackSubmission {
  kind: NotificationFeedbackKind;
  reasonCode?: string;
  pushToken?: string;
}

/** 이 알림을 보내게 한 관심 기술 1개 (끌 수 있게): 종류·code + 서버가 준 이름 + 이 기기가 지금 받는 중인지(서버 기준) */
export interface NotificationFeedbackInterestLink extends InterestTag {
  name: string;
  isSubscribed: boolean;
}

/** 피드백 결과: 보내게 한 관심 기술 + 관심 기술 밖 알림 종류 (악용 중 등, 관심 기술이 없을 때 이유) */
export interface NotificationFeedbackResult {
  kind: NotificationFeedbackKind;
  interestLinks: NotificationFeedbackInterestLink[];
  alertCategories: AlertCategory[];
}

/**
 * 기기 관심 기술에 서버가 받는 중이라고 한 연결 더하기 (결과 시트 알약이 서버 상태로 켜져 보이게)
 * 기기에 없던 것만 더하고 끄는 것은 하지 않음 (끄기는 알약을 눌러 서버에 저장)
 */
export function toInterestsWithSubscribedLinks(interests: AlertInterests, links: NotificationFeedbackInterestLink[]): AlertInterests {
  return links
    .filter((link) => link.isSubscribed && !hasAlertInterest(interests, link))
    .reduce((mergedInterests, link) => toInterestsWithTag(mergedInterests, { kind: link.kind, code: link.code }, true), interests);
}
