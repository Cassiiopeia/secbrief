import type { ArticleFilter, BriefingItem } from '@/data/models/briefing-item';
import type { SbFilterChipOption } from '@/design';

/** 모아 보기 빠른 거르기 3개 (#128): 모든 날짜, 이번 주(월요일 0시 이후 수집분), 악용 중만(CISA KEV 등재) */
export type BrowseQuickFilter = 'allDates' | 'thisWeek' | 'exploitedOnly';

export const BROWSE_QUICK_FILTER_OPTIONS: SbFilterChipOption<BrowseQuickFilter>[] = [
  { value: 'allDates', label: '모든 날짜' },
  { value: 'thisWeek', label: '이번 주' },
  { value: 'exploitedOnly', label: '악용 중만' },
];

/** 모아 보기 요약 줄 (#128): 이번 주 N건 · 새 N건 + 모두 읽음 대상 */
export interface BrowseSummaryView {
  /** 이번 주 12건 (아직 다 못 불러왔으면 12건 이상) */
  weekCountLabel: string;
  /** 새 3건 (이번 주 안 읽은 것, 0건이면 없음) */
  newCountLabel?: string;
  /** 불러온 소식 중 안 읽은 것 (모두 읽음 대상, 비면 버튼 숨김) */
  unreadArticleIds: string[];
}

/** 바탕 필터 + 빠른 거르기 > 목록 조건 (이번 주는 수집 시각, 악용 중만은 서버 KEV 조건) */
export function toBrowseFilter(baseFilter: ArticleFilter, quickFilter: BrowseQuickFilter, weekStart: Date): ArticleFilter {
  switch (quickFilter) {
    case 'thisWeek':
      return { ...baseFilter, collectedSince: weekStart };
    case 'exploitedOnly':
      return { ...baseFilter, isKev: true };
    case 'allDates':
      return baseFilter;
  }
}

/**
 * 불러온 소식 > 요약 줄: 게시일이 이번 주인 건수 (더 불러올 쪽이 남았고 아직 이번 주 안이면 "이상"), 그중 안 읽은 건수
 * 소식이 하나도 없으면 없음 (빈 상태가 대신 말함)
 */
export function toBrowseSummaryView(
  items: BriefingItem[],
  readArticleIds: Set<string>,
  weekStart: Date,
  hasMorePages: boolean,
): BrowseSummaryView | undefined {
  if (items.length === 0) return undefined;
  const weekItems = items.filter((item) => item.publishedAt.getTime() >= weekStart.getTime());
  const hasReachedBeforeWeek = items.some((item) => item.publishedAt.getTime() < weekStart.getTime());
  const isWeekCountExact = !hasMorePages || hasReachedBeforeWeek;
  const newCount = weekItems.filter((item) => !readArticleIds.has(item.id)).length;
  return {
    weekCountLabel: `이번 주 ${weekItems.length}건${isWeekCountExact ? '' : ' 이상'}`,
    newCountLabel: newCount === 0 ? undefined : `새 ${newCount}건`,
    unreadArticleIds: items.filter((item) => !readArticleIds.has(item.id)).map((item) => item.id),
  };
}

/** 빈 상태 문구와 버튼 (#128 시안 ③): 관심 기술 묶음이면 알림 받기 권유, 거르기 중이면 모든 날짜로 */
export interface BrowseEmptyView {
  title: string;
  description: string;
  action?: 'subscribe' | 'showAllDates';
  actionLabel?: string;
}

/** 묶음 이름 + 빠른 거르기 + 관심 기술 묶음인지·켰는지 > 빈 상태 */
export function toBrowseEmptyView(
  title: string,
  quickFilter: BrowseQuickFilter,
  interestTagState: { isSubscribable: boolean; isSubscribed: boolean },
): BrowseEmptyView {
  const isFiltered = quickFilter !== 'allDates';
  const emptyTitle = toEmptyTitle(quickFilter);
  if (interestTagState.isSubscribable && !interestTagState.isSubscribed) {
    return {
      title: emptyTitle,
      description: `${title} 소식은 ${isFiltered ? '여기에' : '아직'} 없어요. 새 소식이 오면 알려 드릴까요?`,
      action: 'subscribe',
      actionLabel: '알림 받기',
    };
  }
  const description = interestTagState.isSubscribed ? '새 소식이 오면 알려 드릴게요.' : `${title} 소식이 올라오면 여기에 보여 드릴게요.`;
  return isFiltered ? { title: emptyTitle, description, action: 'showAllDates', actionLabel: '모든 날짜 보기' } : { title: emptyTitle, description };
}

function toEmptyTitle(quickFilter: BrowseQuickFilter): string {
  switch (quickFilter) {
    case 'thisWeek':
      return '이번 주는 조용해요';
    case 'exploitedOnly':
      return '악용 중인 소식이 없어요';
    case 'allDates':
      return '아직 모은 소식이 없어요';
  }
}
