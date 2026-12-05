import type { ArticleViewer } from '@/data/models/article-detail';
import { SbCountIconButton, SbIconButton } from '@/design';

import { SAVED_ARTICLE_TEXTS } from '../saved-articles/saved-article-texts';
import { useArticleSaveToggle } from '../saved-articles/use-saved-articles';
import { toLikeAccessibilityLabel } from './article-reaction-texts';
import { useArticleReactions } from './use-article-reactions';

/** 상세 아래 줄 좋아요: 숫자는 1 이상일 때만 */
export function ArticleLikeButton({ articleId, likeCount = 0, viewer }: { articleId: string; likeCount?: number; viewer?: ArticleViewer }) {
  const { isLiked, toggleLike } = useArticleReactions(articleId, viewer);
  return (
    <SbCountIconButton
      iconName="thumb-up-off-alt"
      activeIconName="thumb-up-alt"
      isActive={isLiked}
      count={likeCount > 0 ? likeCount : undefined}
      accessibilityLabel={toLikeAccessibilityLabel(isLiked, likeCount)}
      onPress={toggleLike}
    />
  );
}

/** 저장 북마크 (상세 아래 줄·목록 카드 공통) */
export function ArticleSaveButton({ articleId, tone }: { articleId: string; tone?: 'default' | 'quiet' }) {
  const { isSaved, toggleSave } = useArticleSaveToggle(articleId);
  return (
    <SbIconButton
      iconName={isSaved ? 'bookmark' : 'bookmark-border'}
      tone={isSaved ? 'default' : tone}
      accessibilityLabel={isSaved ? SAVED_ARTICLE_TEXTS.unsaveAccessibilityLabel : SAVED_ARTICLE_TEXTS.saveAccessibilityLabel}
      onPress={toggleSave}
    />
  );
}
