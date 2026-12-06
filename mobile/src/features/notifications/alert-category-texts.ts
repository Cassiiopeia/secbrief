import type { AlertCategory } from '@/data/models/alert-category';
import type { AppNotificationKind } from '@/data/models/app-notification';
import type { SbBadgeTone, SbIconName, SbKindIconTone } from '@/design';

/** 알림 종류 아이콘 타일 내용 (알림함 행·알림 상세 머리, #124) */
export interface NotificationKindIcon {
  iconName: SbIconName;
  tone: SbKindIconTone;
}

/**
 * 알림 종류 > 화면 문구·아이콘 단일 원본 (설정 스위치, 알림함 배지·아이콘, 알림 상세 설명)
 * title 이름, detail 스위치 설명, badgeLabel·badgeTone 알림함 배지, reason 알림 상세에서 왜 알렸는지, icon 종류 타일
 */
export const ALERT_CATEGORY_TEXTS: Record<
  AlertCategory,
  { title: string; detail: string; badgeLabel: string; badgeTone: SbBadgeTone; reason: string; icon: NotificationKindIcon }
> = {
  KISA_URGENT: {
    title: 'KISA 긴급 공지',
    detail: 'KISA 보호나라가 긴급으로 올린 공지',
    badgeLabel: 'KISA 긴급',
    badgeTone: 'urgent',
    reason: 'KISA 보호나라가 긴급으로 알린 공지예요',
    icon: { iconName: 'campaign', tone: 'urgent' },
  },
  KEV: {
    title: '악용 중인 취약점',
    detail: 'CISA KEV 에 오른 취약점',
    badgeLabel: '악용 중',
    badgeTone: 'exploited',
    reason: '실제 공격에 쓰인 것이 확인된 취약점이에요 (CISA KEV 등재)',
    icon: { iconName: 'local-fire-department', tone: 'exploited' },
  },
  CRITICAL_CVE: {
    title: '그 밖의 고위험 취약점',
    detail: '관심 기술이 아니어도 CVSS 9.0 이상이면 받아요',
    badgeLabel: '고위험',
    badgeTone: 'critical',
    reason: 'CVSS 9.0 이상으로 평가된 고위험 취약점이에요',
    icon: { iconName: 'warning', tone: 'critical' },
  },
  INTEREST: {
    title: '관심 기술',
    detail: '고른 제품·분야·생태계 소식',
    badgeLabel: '관심 기술',
    badgeTone: 'notice',
    reason: '고른 관심 기술(제품·분야·생태계)에 맞는 소식이에요',
    icon: { iconName: 'track-changes', tone: 'interest' },
  },
};

/** 종류 묶음이 없는 기록의 아이콘 (공지사항, 아침 요약, 논문 묶음, 관심 사안, 구독 CVE). 긴급 알림은 대표 알림 종류의 icon */
export const NOTIFICATION_KIND_ICONS: Record<Exclude<AppNotificationKind, 'ALERT'>, NotificationKindIcon> = {
  NOTICE: { iconName: 'notifications', tone: 'notice' },
  DIGEST: { iconName: 'wb-sunny', tone: 'digest' },
  PAPER_DIGEST: { iconName: 'menu-book', tone: 'digest' },
  FOLLOWED_STORY_UPDATE: { iconName: 'visibility', tone: 'interest' },
  CVE_CHANGE: { iconName: 'update', tone: 'interest' },
};
