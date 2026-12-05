import type { ArticleViewer } from '@/data/models/article-detail';
import { SbSectionHeader, SbSubscribePill } from '@/design';

import { useIsAccountFeatureAvailable } from '../account/use-sign-in-options';
import { ARTICLE_REACTION_TEXTS } from './article-reaction-texts';
import { useArticleReactions } from './use-article-reactions';

/** 사안 구역 머리 (#240): 제목 + 관심 있어요 알약. 계정 기능이 닫혀 있으면 알약 없이 원래 설명 */
export function ArticleFollowHeader({
  articleId,
  viewer,
  title,
  caption,
}: {
  articleId: string;
  viewer?: ArticleViewer;
  title: string;
  /** 계정 기능이 닫혀 있을 때의 설명 */
  caption?: string;
}) {
  const isAccountFeatureAvailable = useIsAccountFeatureAvailable();
  const { isFollowing, toggleFollow } = useArticleReactions(articleId, viewer);
  if (!isAccountFeatureAvailable) return <SbSectionHeader title={title} caption={caption} />;
  return (
    <SbSectionHeader
      title={title}
      caption={ARTICLE_REACTION_TEXTS.followCaption}
      accessory={
        <SbSubscribePill
          label={ARTICLE_REACTION_TEXTS.followLabel}
          iconName="visibility"
          activeIconName="visibility"
          isOn={isFollowing}
          accessibilityLabel={ARTICLE_REACTION_TEXTS.followAccessibilityLabel}
          onPress={toggleFollow}
        />
      }
    />
  );
}
