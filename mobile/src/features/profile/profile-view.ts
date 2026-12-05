/**
 * 프로필 화면 값 변환 (#241): 함께한 시기, 최근 본 순서, 관심 사안 행
 */
import { toKoreanYearMonth } from '@/core/format/briefing-date-formatter';
import type { FollowedStory } from '@/data/models/account';

import { PROFILE_TEXTS } from './profile-texts';

/** 계정 생성 시각 > 2026년 12월부터 함께했어요 (모르거나 읽을 수 없으면 undefined: 줄 없음) */
export function toJoinedLabel(createdAt: string | undefined): string | undefined {
  if (createdAt === undefined) return undefined;
  const createdDate = new Date(createdAt);
  if (Number.isNaN(createdDate.getTime())) return undefined;
  return `${toKoreanYearMonth(createdDate)}부터 함께했어요`;
}

/** 읽은 기사 ID(오래된 것부터) > 최근 본 순서 */
export function toRecentArticleIds(readArticleIds: string[]): string[] {
  return [...readArticleIds].reverse();
}

/** 관심 사안 > 행 글: 출처·소식 수, 새 소식 표시(있을 때만), 읽기 도우미 한 줄 */
export function toFollowedStoryRowView(story: FollowedStory) {
  const detail = [story.sourceName, `소식 ${story.articleCount}건`].filter((part) => part !== '').join(' · ');
  const newsLabel = story.newArticleCount > 0 ? PROFILE_TEXTS.toNewsBadgeLabel(story.newArticleCount) : undefined;
  const accessibilityLabel = [story.title, detail, newsLabel].filter((part) => part !== undefined).join(', ');
  return { title: story.title, detail, newsLabel, accessibilityLabel };
}
