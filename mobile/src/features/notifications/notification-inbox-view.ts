import { toAbsoluteDate, toClockTime, toRelativeTime } from '@/core/format/briefing-date-formatter';
import { toDayGroupLabel, toLocalDayKey } from '@/core/format/notification-date-formatter';
import type { AppNotificationKind, AppNotificationSummary, InboxNotificationKind } from '@/data/models/app-notification';
import type { SbBadgeContent } from '@/design';

import type { NotificationKindIcon } from './alert-category-texts';
import { toNotificationHeadlineView } from './notification-headline-view';
import { type AppNotificationNewnessBaseline, isNotificationNew } from './notification-read-state';

/** 알림함 한 줄 표시 내용 (긴급 알림·공지사항 공통 틀, #124 종류 아이콘 > 제목 > 설명 > 지표) */
export interface NotificationInboxRowView {
  id: number;
  kind: AppNotificationKind;
  /** 종류 아이콘 타일 */
  icon: NotificationKindIcon;
  /** 지표 배지: 종류, 악용 중, 최고 CVSS (공지사항은 없음) */
  badges: SbBadgeContent[];
  /** 공지사항 고정 표시 */
  isPinned: boolean;
  /** 긴급 알림: 대표 제품·회사 (+ 외 N건), 없으면 서버 제목 */
  title: string;
  /** 긴급 알림: 한 줄 결론 > 대표 기사 제목, 공지사항: 본문 앞부분 */
  detail: string;
  /** 오늘 묶음 상대 표기(3시간 전), 그 밖 시각(22:51), 공지사항 날짜(2026.11.27) */
  timeLabel: string;
  isNew: boolean;
  accessibilityLabel: string;
}

/** 날짜 묶음 한 개 (목록에서 머리 칸 + 알림 칸들) */
export interface NotificationInboxSection {
  key: string;
  /** 묶음 이름 (공지사항은 묶지 않아 없음) */
  title?: string;
  data: NotificationInboxRowView[];
}

const NEW_ACCESSIBILITY_PREFIX = '새 알림';
const PINNED_ACCESSIBILITY_TEXT = '고정된 공지';

/** 목록 한 줄 > 표시 내용 (새 글 판정 포함) */
export function toNotificationInboxRowView(
  summary: AppNotificationSummary,
  baseline: AppNotificationNewnessBaseline,
  now: Date,
): NotificationInboxRowView {
  const isNew = isNotificationNew(summary, baseline, now);
  const headline = toNotificationHeadlineView(summary);
  const timeLabel = summary.kind === 'ALERT' ? toAlertTimeLabel(summary.createdAt, now) : toAbsoluteDate(summary.createdAt);
  const isPinned = summary.kind === 'NOTICE' && summary.isPinned;
  return {
    id: summary.id,
    kind: summary.kind,
    icon: headline.icon,
    badges: headline.indicatorBadges,
    isPinned,
    title: headline.title,
    detail: headline.detail,
    timeLabel,
    isNew,
    accessibilityLabel: [
      isNew ? NEW_ACCESSIBILITY_PREFIX : undefined,
      isPinned ? PINNED_ACCESSIBILITY_TEXT : undefined,
      headline.title,
      ...headline.indicatorBadges.map((badge) => badge.label),
      headline.detail,
      timeLabel,
    ]
      .filter((part) => part !== undefined && part.length > 0)
      .join(', '),
  };
}

/**
 * 표시 내용 > 구역: 긴급 알림은 기기 달력 날짜별 묶음(오늘, 어제, 날짜), 공지사항은 서버 순서(고정 먼저) 한 구역
 * summaries 와 rowViews 는 같은 순서 (묶음 기준은 작성 시각)
 */
export function toNotificationInboxSections(
  kind: InboxNotificationKind,
  summaries: AppNotificationSummary[],
  rowViews: NotificationInboxRowView[],
  now: Date,
): NotificationInboxSection[] {
  if (rowViews.length === 0) return [];
  if (kind === 'NOTICE') return [{ key: 'notices', data: rowViews }];
  const sections: NotificationInboxSection[] = [];
  summaries.forEach((summary, index) => {
    const key = toLocalDayKey(summary.createdAt);
    const lastSection = sections[sections.length - 1];
    if (lastSection?.key === key) lastSection.data.push(rowViews[index]);
    else sections.push({ key, title: toDayGroupLabel(summary.createdAt, now), data: [rowViews[index]] });
  });
  return sections;
}

/** 알림함 목록 한 칸 2종: 날짜 머리, 알림 한 줄 (indexInSection: 묶음 안 순번, 등장 순서용) */
export type NotificationInboxListItem =
  | { type: 'header'; key: string; title: string }
  | { type: 'row'; key: string; rowView: NotificationInboxRowView; indexInSection: number };

/** 구역 > 한 줄 목록 (#142 긴 목록 재활용): 이름 있는 구역만 머리 칸 > 그 구역 알림 칸들 */
export function toNotificationInboxListItems(sections: NotificationInboxSection[]): NotificationInboxListItem[] {
  return sections.flatMap((section) => [
    ...(section.title === undefined ? [] : [{ type: 'header' as const, key: `header-${section.key}`, title: section.title }]),
    ...section.data.map((rowView, indexInSection) => ({ type: 'row' as const, key: `row-${rowView.id}`, rowView, indexInSection })),
  ]);
}

// 같은 날은 상대 표기, 그 전은 시각 (날짜는 묶음 이름에 있음)
function toAlertTimeLabel(createdAt: Date, now: Date): string {
  return toLocalDayKey(createdAt) === toLocalDayKey(now) ? toRelativeTime(createdAt, now) : toClockTime(createdAt);
}

/** 알림함 빈 상태의 알림 켜기 안내 (긴급 알림 칸에서 알림 종류가 모두 꺼진 기기만: 알림을 쓸 수 없는 기기·공지사항 칸은 없음) */
export interface NotificationInboxEnableAlertPrompt {
  description: string;
  actionLabel: string;
}

export function toNotificationInboxEnableAlertPrompt(
  kind: InboxNotificationKind,
  hasEnabledAlertCategory: boolean,
  isPushAvailable: boolean,
): NotificationInboxEnableAlertPrompt | undefined {
  if (kind !== 'ALERT' || hasEnabledAlertCategory || !isPushAvailable) return undefined;
  return { description: '알림을 켜면 긴급 보안 소식을 바로 알려 드려요.', actionLabel: '알림 켜러 가기' };
}
