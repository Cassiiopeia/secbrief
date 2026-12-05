import type { ArticleKind } from '@/data/models/briefing-item';
import { type SbArticleProductChip, SbArticleRow, SbHeadlineCard, SbOneLineRow } from '@/design';

import { useIsAccountFeatureAvailable } from '../account/use-sign-in-options';
import { ArticleSaveButton } from '../article-reactions/article-reaction-buttons';
import { type TagCatalogIndex } from '../catalog/tag-catalog-view';
import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { openProductArticles } from '../browse/open-tag-articles';
import type { ArticleFeedPresentation } from './article-feed-layout';
import type { ArticleRowView } from './article-row-view';
import { useArticleOpener } from './use-article-opener';
import { useReadArticleIds } from './use-read-articles';

interface ArticleFeedItemProps {
  rowView: ArticleRowView;
  /** headline 큰 카드, card 중간 카드, compact 조밀한 행, oneLine 한 줄 행(#93) */
  presentation: ArticleFeedPresentation | 'oneLine';
  /** 큰 카드 배치 (기본 wide: 화면 너비, rail: 가로 레일 안) */
  headlineLayout?: 'rail' | 'wide';
  /** 목록 자리만 봐도 아는 종류 (머리 줄은 종류를 쓰지 않아 지금은 읽지 않음, 목록이 넘겨 주는 값) */
  impliedKind?: ArticleKind;
  /** 안 읽은 소식 제목 앞 점 (모아 보기, #128) */
  hasUnreadDot?: boolean;
  /** 카탈로그 제품이면 제품 칩 (누르면 제품 화면, #128) */
  hasProductChip?: boolean;
  /** 읽은 소식 제목을 흐리게 (최근 본 소식은 모두 읽은 글이라 끔, #241) */
  isReadDimmed?: boolean;
}

/**
 * 소식 한 건 표현 (모든 목록·레일 공통): 표현 크기에 맞는 디자인 컴포넌트 고르기, 누르면 앱 안 상세. 그림 없으면 큰 카드만 주제 커버(#125)
 * 위계 (#137): 머리 줄(상태 배지 1개 + 분류 · 출처 · 시간) > 제목 > AI 한 줄 요약 > (제품 칩). 해시태그는 상세에서만
 */
export function ArticleFeedItem({
  rowView,
  presentation,
  headlineLayout = 'wide',
  hasUnreadDot = false,
  hasProductChip = false,
  isReadDimmed = true,
}: ArticleFeedItemProps) {
  const openArticle = useArticleOpener();
  const isAccountFeatureAvailable = useIsAccountFeatureAvailable();
  const isRead = useReadArticleIds().has(rowView.id) && isReadDimmed;
  const catalogIndex = useTagCatalogIndex();
  const onPress = () => openArticle(rowView);
  const isCompact = presentation === 'compact';
  // 저장은 목록 카드(큰 카드·중간 카드) 머리 줄 오른쪽 끝 (#240), 좋아요·관심은 상세에서
  const saveButton = isAccountFeatureAvailable ? <ArticleSaveButton articleId={rowView.id} tone="quiet" /> : undefined;
  const productChip = hasProductChip ? toProductChip(rowView, catalogIndex) : undefined;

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
        kicker={rowView.kicker}
        footnote={rowView.footnoteLabel}
        imageUrl={rowView.imageUrl}
        topicCover={rowView.topicCover}
        cvss={rowView.cvss}
        isRead={isRead}
        metaAction={saveButton}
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
      kicker={rowView.kicker}
      footnote={rowView.footnoteLabel}
      cvss={rowView.cvss}
      imageUrl={rowView.imageUrl}
      isRead={isRead}
      hasUnreadDot={hasUnreadDot}
      productChip={productChip}
      metaAction={isCompact ? undefined : saveButton}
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
