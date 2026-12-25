import type { InterestTagKind } from '@/data/models/alert-interest';
import type { CatalogTag } from '@/data/models/catalog-tag';

import type { SingleAlertInterestSaveResult } from '../notifications/push-registration-service';

/** 알림 받기 알약 글자 (#128 시안 B): 꺼짐 알림 받기, 켜짐 알림 받는 중 */
export const SUBSCRIBE_PILL_LABELS = { off: '알림 받기', on: '알림 받는 중' } as const;

/** 종류 이름 (시트·안내 문구) */
export const INTEREST_TAG_KIND_LABELS: Record<InterestTagKind, string> = { PRODUCT: '제품', FIELD: '분야', ECOSYSTEM: '생태계' };

/** 종류별 무엇을 알려 주는지 (알림 판정 AlertRoutingPolicy: 제품은 전부, 분야·생태계는 주요 + 아침 요약에 더, #410) */
export const INTEREST_TAG_ALERT_SCOPES: Record<InterestTagKind, string> = {
  PRODUCT: '이 제품 소식이 올라오면 알려 드려요',
  FIELD: '주요 취약점이 올라오면 알려 드려요. 아침 요약엔 더 담아요',
  ECOSYSTEM: '주요 취약점이 올라오면 알려 드려요. 아침 요약엔 더 담아요',
};

/** 권한이 없을 때 목록 위 안내 (e-2): 관심 기술에는 넣었고, 기기 설정에서 허용하면 받음 */
export const PERMISSION_DENIED_NOTICE = {
  message: '관심 기술에 넣었어요. 기기 설정에서 알림을 허용하면 바로 받아요.',
  actionLabel: '설정 열기',
} as const;

/** 알약 읽기 도우미 문구: 네트워크 장비 알림 받기 */
export function toSubscribePillAccessibilityLabel(tagName: string): string {
  return `${tagName} 알림 받기`;
}

/** 켜기·끄기 결과 > 알림 막대 문구 (켬·끔 / 기기에만 / 권한 없음) */
export function toSubscriptionSavedMessage(tagName: string, isSubscribed: boolean, outcome: SingleAlertInterestSaveResult['outcome']): string {
  if (outcome === 'permissionDenied') return toInterestListMessage(tagName, '관심 기술에', '넣었어요');
  if (outcome === 'deviceOnly') {
    return isSubscribed
      ? `${toInterestListMessage(tagName, '관심 기술에', '넣었어요')}. 알림은 앱에서 받을 수 있어요`
      : toInterestListMessage(tagName, '관심 기술에서', '뺐어요');
  }
  return isSubscribed ? `${tagName} 알림을 켰어요` : `${tagName} 알림을 껐어요`;
}

// 한글 음절 범위와 받침 수 (받침이 있으면 "을", 없으면 "를")
const HANGUL_SYLLABLE_FIRST_CODE = 0xac00;
const HANGUL_SYLLABLE_LAST_CODE = 0xd7a3;
const HANGUL_FINAL_CONSONANT_COUNT = 28;

/** 관심 기술에 네트워크 장비를 넣었어요 (한글로 끝나지 않는 이름은 조사 없이: 관심 기술에 넣었어요: Palo Alto) */
function toInterestListMessage(tagName: string, place: string, verb: string): string {
  const lastCode = tagName.charCodeAt(tagName.length - 1);
  if (lastCode < HANGUL_SYLLABLE_FIRST_CODE || lastCode > HANGUL_SYLLABLE_LAST_CODE) return `${place} ${verb}: ${tagName}`;
  const objectParticle = (lastCode - HANGUL_SYLLABLE_FIRST_CODE) % HANGUL_FINAL_CONSONANT_COUNT === 0 ? '를' : '을';
  return `${place} ${tagName}${objectParticle} ${verb}`;
}

/** 저장 실패 알림 막대 문구 (에러 코드 함께, 알약은 이전 상태로 돌아감) */
export function toSubscriptionFailedMessage(isSubscribed: boolean, errorCode: string): string {
  return `${isSubscribed ? '알림을 켜지' : '알림을 끄지'} 못했어요. 다시 눌러 주세요 (${errorCode})`;
}

/** 카탈로그 항목 > 화면에 쓰는 이름 (짧은 이름) */
export function toInterestTagName(tag: CatalogTag): string {
  return tag.shortName;
}
