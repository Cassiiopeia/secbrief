import type { StoryArticle } from '@/data/models/article-detail';

import { type ArticleRowView, toArticleRowView } from '../articles/article-row-view';
import { STORY_TEXTS } from './story-texts';

/**
 * 같은 사건 보도 > 상세 행 (#163): 서버 순서(대표 먼저 > 최신순) 그대로, 대표는 배지 맨 앞에 "대표"
 */
export function toStoryArticleRowViews(storyArticles: StoryArticle[], currentArticleId: string, now: Date): ArticleRowView[] {
  return storyArticles
    .filter((storyArticle) => storyArticle.article.id !== currentArticleId)
    .map((storyArticle) => {
      const rowView = toArticleRowView(storyArticle.article, now);
      if (!storyArticle.isLead) return rowView;
      return {
        ...rowView,
        badges: [{ label: STORY_TEXTS.leadBadgeLabel, tone: 'notice' as const }, ...rowView.badges],
        accessibilityLabel: `${STORY_TEXTS.leadBadgeLabel}, ${rowView.accessibilityLabel}`,
      };
    });
}
