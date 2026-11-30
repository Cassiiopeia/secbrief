import type { ArticleStorySummary } from '@/data/models/briefing-item';

/**
 * 같은 사건 묶음 화면 문구 단일 원본 (#163): 목록 카드 아래 줄 "관련 보도 N건", 상세 구역 제목·설명, 대표 표시
 */
export const STORY_TEXTS = {
  sectionCaption: '다른 매체·기관이 같은 사건을 다룬 글이에요',
  leadFootnote: '대표 보도',
} as const;

/** 묶음 > 목록 메타 줄 끝 표시 (이 기사 빼고 N건, 묶음 없으면 없음) */
export function toRelatedCoverageLabel(story: ArticleStorySummary | undefined): string | undefined {
  if (story === undefined) return undefined;
  const relatedCount = story.articleCount - 1;
  return relatedCount > 0 ? `관련 보도 ${relatedCount}건` : undefined;
}

/** 상세 구역 제목 */
export function toStorySectionTitle(storyArticleCount: number): string {
  return `같은 사건 보도 ${storyArticleCount}건`;
}
