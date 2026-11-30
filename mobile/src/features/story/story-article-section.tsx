import { View } from 'react-native';

import { SbSectionHeader } from '@/design';

import { ArticleFeedItem } from '../articles/article-feed-item';
import type { ArticleRowView } from '../articles/article-row-view';
import { STORY_TEXTS, toStorySectionTitle } from './story-texts';

/**
 * 같은 사건 보도 구역 (기사 상세, #163): 머리(같은 사건 보도 N건 + 설명) > 조밀한 행 (대표 먼저). 행이 없으면 그리지 않음
 */
export function StoryArticleSection({ storyArticles }: { storyArticles: ArticleRowView[] }) {
  if (storyArticles.length === 0) return null;
  return (
    <View>
      <SbSectionHeader title={toStorySectionTitle(storyArticles.length)} caption={STORY_TEXTS.sectionCaption} />
      <View role="list">
        {storyArticles.map((storyArticle) => (
          <ArticleFeedItem key={storyArticle.id} rowView={storyArticle} presentation="compact" />
        ))}
      </View>
    </View>
  );
}
