import type { StoryArticle } from '@/data/models/article-detail';

import { type ArticleRowView, toArticleRowView } from '../articles/article-row-view';
import { STORY_TEXTS } from './story-texts';

/**
 * 같은 사건 보도 > 상세 행 (#163): 서버 순서(대표 먼저 > 최신순) 그대로, 대표는 카드 아래 줄에 "대표 보도"
 */
export function toStoryArticleRowViews(storyArticles: StoryArticle[], currentArticleId: string, now: Date): ArticleRowView[] {
  return storyArticles
    .filter((storyArticle) => storyArticle.article.id !== currentArticleId)
    .map((storyArticle) => {
      const rowView = toArticleRowView(storyArticle.article, now);
      // 같은 사건 구역 안이라 "관련 보도 N건" 대신 대표만 카드 아래 줄에 (머리 줄 상태 배지는 그대로)
      return {
        ...rowView,
        footnoteLabel: storyArticle.isLead ? STORY_TEXTS.leadFootnote : undefined,
        accessibilityLabel: storyArticle.isLead ? `${STORY_TEXTS.leadFootnote}, ${rowView.accessibilityLabel}` : rowView.accessibilityLabel,
      };
    });
}
