import type { ArticleKind } from '@/data/models/briefing-item';
import { type SbArticleHashtags, type SbArticleProductChip, SbArticleRow, type SbBadgeContent, SbHeadlineCard, SbOneLineRow } from '@/design';

import { type TagCatalogIndex } from '../catalog/tag-catalog-view';
import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { openProductArticles } from '../browse/open-tag-articles';
import { toHashtagAccessibilityLabel } from '../keywords/keyword-view-state';
import { openKeywordArticles } from '../keywords/open-keyword-articles';
import { toFeedBadges } from './article-badges';
import type { ArticleFeedPresentation } from './article-feed-layout';
import { toKindLabel } from './article-labels';
import type { ArticleRowView } from './article-row-view';
import { useArticleOpener } from './use-article-opener';
import { useReadArticleIds } from './use-read-articles';

interface ArticleFeedItemProps {
  rowView: ArticleRowView;
  /** headline 큰 카드, card 중간 카드, compact 조밀한 행, oneLine 한 줄 행(#93) */
  presentation: ArticleFeedPresentation | 'oneLine';
  /** 큰 카드 배치 (기본 wide: 화면 너비, rail: 가로 레일 안) */
  headlineLayout?: 'rail' | 'wide';
  /** 목록 자리만 봐도 아는 종류 (그 종류 배지는 생략. 예: 취약점 탭의 취약점) */
  impliedKind?: ArticleKind;
  /** 안 읽은 소식 제목 앞 점 (모아 보기, #128) */
  hasUnreadDot?: boolean;
  /** 카탈로그 제품이면 제품 칩 (누르면 제품 화면, #128) */
  hasProductChip?: boolean;
}

/**
 * 소식 한 건 표현 (모든 목록·레일 공통): 표현 크기에 맞는 디자인 컴포넌트 고르기, 누르면 앱 안 상세, 해시태그 누르면 키워드 목록
 * 배지는 2개까지 (조밀한 행은 분류 배지 없이), 해시태그는 카드에만. 읽은 소식은 제목을 흐리게. 제목 아래 줄은 한 줄 결론 우선
 * 그림은 실제 대표 이미지만. 없으면 큰 카드는 주제 커버(#125), 행은 글만(제목 전체)
 */
export function ArticleFeedItem({
  rowView,
  presentation,
  headlineLayout = 'wide',
  impliedKind,
  hasUnreadDot = false,
  hasProductChip = false,
}: ArticleFeedItemProps) {
  const openArticle = useArticleOpener();
  const isRead = useReadArticleIds().has(rowView.id);
  const catalogIndex = useTagCatalogIndex();
  const onPress = () => openArticle(rowView);
  const isCompact = presentation === 'compact';
  const productChip = hasProductChip ? toProductChip(rowView, catalogIndex) : undefined;
  const feedBadges = rowView.tagBadges.length > 0 ? toTaggedFeedBadges(rowView) : toFeedBadges(rowView.badges, isCompact, impliedKind && toKindLabel(impliedKind));
  // 제품 칩이 있으면 회사·제품 배지는 빼서 같은 대상을 두 번 보이지 않게 (제목 속 이름 배지 포함)
  const badges = productChip === undefined ? feedBadges : feedBadges.filter((badge) => badge.tone !== 'subject');
  const hashtags: SbArticleHashtags | undefined =
    rowView.hashtags.length === 0
      ? undefined
      : { hashtags: rowView.hashtags, toAccessibilityLabel: toHashtagAccessibilityLabel, onHashtagPress: openKeywordArticles };

  if (presentation === 'oneLine') {
    return (
      <SbOneLineRow
        leadingLabel={rowView.leadingName}
        title={rowView.title}
        trailingLabel={rowView.oneLineTrailingLabel}
        severityTone={rowView.cvss?.tone}
        isRead={isRead}
        accessibilityLabel={rowView.accessibilityLabel}
        onPress={onPress}
      />
    );
  }
  if (presentation === 'headline') {
    return (
      <SbHeadlineCard
        layout={headlineLayout}
        title={rowView.title}
        secondaryLine={rowView.secondaryLine}
        metaLabel={rowView.compactMetaLabel}
        translatedMarkLabel={rowView.translatedMarkLabel}
        badges={badges}
        imageUrl={rowView.imageUrl}
        topicCover={rowView.topicCover}
        cvss={rowView.cvss}
        hashtags={hashtags}
        isRead={isRead}
        accessibilityLabel={rowView.accessibilityLabel}
        onPress={onPress}
      />
    );
  }
  return (
    <SbArticleRow
      density={isCompact ? 'compact' : 'card'}
      title={rowView.title}
      secondaryLine={rowView.secondaryLine}
      metaLabel={rowView.compactMetaLabel}
      translatedMarkLabel={rowView.translatedMarkLabel}
      badges={badges}
      cvss={rowView.cvss}
      imageUrl={rowView.imageUrl}
      hashtags={hashtags}
      isRead={isRead}
      hasUnreadDot={hasUnreadDot}
      productChip={productChip}
      accessibilityLabel={rowView.accessibilityLabel}
      onPress={onPress}
    />
  );
}

/** 카탈로그 제품 > 제품 칩 (카탈로그에 없으면 없음: 제목 속 이름만으로는 제품 화면을 열지 않음) */
function toProductChip(rowView: ArticleRowView, catalogIndex: TagCatalogIndex): SbArticleProductChip | undefined {
  const product = catalogIndex.findTag('PRODUCT', rowView.productCode);
  if (product === undefined) return undefined;
  return {
    label: product.shortName,
    accessibilityLabel: `${product.shortName} 소식 모아 보기`,
    onPress: () => openProductArticles(product.code),
  };
}

// 분류 태그가 있는 목록(취약점 탭): 강한 배지 1개(악용 중 > 긴급) + 분류 태그(주요 이유 > 생태계 > 분야), 모두 3개까지 (#93)
const STRONG_BADGE_TONES: SbBadgeContent['tone'][] = ['exploited', 'urgent'];
const TAGGED_FEED_BADGE_MAXIMUM_COUNT = 3;

function toTaggedFeedBadges(rowView: ArticleRowView): SbBadgeContent[] {
  const strongBadge = STRONG_BADGE_TONES.map((tone) => rowView.badges.find((badge) => badge.tone === tone)).find((badge) => badge !== undefined);
  const badges = strongBadge === undefined ? rowView.tagBadges : [strongBadge, ...rowView.tagBadges];
  return badges.slice(0, TAGGED_FEED_BADGE_MAXIMUM_COUNT);
}
