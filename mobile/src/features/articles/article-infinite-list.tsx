import type { InfiniteData, UseInfiniteQueryResult } from '@tanstack/react-query';
import type { ReactElement } from 'react';
import { StyleSheet } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import type { ArticlePage } from '@/data/models/article-page';
import type { ArticleKind } from '@/data/models/briefing-item';
import {
  SbEmptyState,
  SbErrorState,
  SbListEntrance,
  SbLoadingSkeleton,
  type SbLoadingSkeletonVariant,
  SbVirtualList,
  createSbRefreshControl,
  sbSpacing,
  useSbTheme,
} from '@/design';

import { useAdReadiness } from '../ads/ad-readiness-store';
import { useAdSmokeAutoScroll } from '../ads/ad-smoke-auto-drive';
import { type FeedCell, toFeedCellsWithAds } from '../ads/feed-ad-slots';
import { FeedNativeAd } from '../ads/feed-native-ad';
import type { TagCatalogIndex } from '../catalog/tag-catalog-view';
import { ArticleFeedItem } from './article-feed-item';
import { type ArticleFeedPresentation, type ArticleListPurpose, toArticleFeedPresentation } from './article-feed-layout';
import { type ArticleRowView, toArticleRowView } from './article-row-view';

interface ArticleInfiniteListProps {
  articlePagesQuery: UseInfiniteQueryResult<InfiniteData<ArticlePage>>;
  /** 목록 위에 붙는 머리 (머리글, 필터 칩, 다른 묶음) */
  listHeader?: ReactElement;
  /** feed 훑어보는 피드(중요도별 카드·행), lookup 찾는 목록(조밀한 행만) */
  listPurpose: ArticleListPurpose;
  /** 피드의 맨 위 한 건을 대표 자리(큰 카드)로 보여 줄지 */
  hasLeadCard?: boolean;
  /** 목록 자리만 봐도 아는 종류 (그 종류 배지는 생략) */
  impliedKind?: ArticleKind;
  /** 로딩 뼈대 배치 (썸네일 있는 목록 articleRows, 글만 있는 목록 listRows) */
  skeletonVariant: SbLoadingSkeletonVariant;
  emptyTitle: string;
  emptyDescription: string;
  /** 빈 상태에서 다른 보기로 가는 버튼 (예: 전체 보기) */
  emptyAction?: { label: string; onPress: () => void };
  isPullRefreshing: boolean;
  onPullRefresh: () => void;
  /** 분류 태그를 보일 카탈로그 (#93, 없으면 기존 배지) */
  catalogIndex?: TagCatalogIndex;
  /** 모든 소식을 한 줄 행으로 (#93 오픈소스의 주요 아닌 소식) */
  isOneLineOnly?: boolean;
  /** 앞 N건만 보이고 다음 페이지를 부르지 않음 (펼치기 전) */
  maximumVisibleCount?: number;
  /** 목록 끝 (예: N건 더 보기 버튼) */
  listFooter?: ReactElement;
  /** 안 읽은 소식 제목 앞 점 (모아 보기, #128) */
  hasUnreadDots?: boolean;
  /** 카탈로그 제품 칩 (누르면 제품 화면, #128) */
  hasProductChips?: boolean;
  /** 소식 사이 네이티브 광고 자리 (#231, 광고 준비가 끝났을 때만 보임) */
  hasFeedAds?: boolean;
}

// 다음 페이지를 불러오는 동안 목록 끝에 보이는 뼈대 행 수
const NEXT_PAGE_SKELETON_ROW_COUNT = 2;

/** 소식 한 칸: 소식 + 보일 모양 (모양이 재활용 칸 종류) */
interface ArticleListCell {
  rowView: ArticleRowView;
  presentation: ArticleFeedPresentation | 'oneLine';
}

// 광고 칸 재활용 종류
const AD_CELL_TYPE = 'ad';

/**
 * 소식 무한 목록: 머리 > 소식들 (피드는 중요도에 따라 큰 카드·중간 카드·조밀한 행, 찾는 목록은 조밀한 행. 끝에 닿으면 다음 페이지) > 상태(로딩·오류·빈 상태)
 * 오류는 목록 자리에만 보여 머리 쪽 묶음은 그대로 남음
 */
export function ArticleInfiniteList({
  articlePagesQuery,
  listHeader,
  listPurpose,
  hasLeadCard = false,
  impliedKind,
  skeletonVariant,
  emptyTitle,
  emptyDescription,
  emptyAction,
  isPullRefreshing,
  onPullRefresh,
  catalogIndex,
  isOneLineOnly = false,
  maximumVisibleCount,
  listFooter,
  hasUnreadDots = false,
  hasProductChips = false,
  hasFeedAds = false,
}: ArticleInfiniteListProps) {
  const { colors } = useSbTheme();
  const { canRequestAds } = useAdReadiness();
  const now = new Date();
  const allRowViews = (articlePagesQuery.data?.pages ?? [])
    .flatMap((page) => page.items)
    .map((item) => toArticleRowView(item, now, catalogIndex));
  const rowViews = maximumVisibleCount === undefined ? allRowViews : allRowViews.slice(0, maximumVisibleCount);
  const articleCells: ArticleListCell[] = rowViews.map((rowView, rowIndex) => ({
    rowView,
    presentation: isOneLineOnly
      ? 'oneLine'
      : toArticleFeedPresentation(
          { importance: rowView.importance, publishedAt: rowView.publishedAt, listPurpose, isLead: hasLeadCard && rowIndex === 0 },
          now,
        ),
  }));
  const cells = toFeedCellsWithAds(articleCells, hasFeedAds && canRequestAds);
  const listRef = useAdSmokeAutoScroll<FeedCell<ArticleListCell>>(cells.findIndex((cell) => cell.kind === 'ad'));

  const onEndReached = () => {
    // 이미 불러오는 중이거나 앞 N건만 보이는 동안은 다시 부르지 않음
    if (maximumVisibleCount === undefined && articlePagesQuery.hasNextPage && !articlePagesQuery.isFetchingNextPage) {
      void articlePagesQuery.fetchNextPage();
    }
  };

  return (
    <SbVirtualList
      ref={listRef}
      data={cells}
      keyExtractor={toCellKey}
      getItemType={(cell) => (cell.kind === 'ad' ? AD_CELL_TYPE : cell.item.presentation)}
      // 칸 밖 값이 바뀌면 보이는 칸을 다시 그림
      extraData={{ impliedKind, hasUnreadDots, hasProductChips }}
      renderItem={({ item: cell }) =>
        cell.kind === 'ad' ? (
          <FeedNativeAd />
        ) : (
          <SbListEntrance itemIndex={cell.itemIndex}>
            <ArticleFeedItem
              rowView={cell.item.rowView}
              presentation={cell.item.presentation}
              impliedKind={impliedKind}
              hasUnreadDot={hasUnreadDots}
              hasProductChip={hasProductChips}
            />
          </SbListEntrance>
        )
      }
      ListHeaderComponent={listHeader}
      ListEmptyComponent={renderListState()}
      ListFooterComponent={
        articlePagesQuery.isFetchingNextPage ? (
          <SbLoadingSkeleton variant={skeletonVariant} rowCount={NEXT_PAGE_SKELETON_ROW_COUNT} />
        ) : (
          listFooter
        )
      }
      onEndReached={onEndReached}
      keyboardShouldPersistTaps="handled"
      contentContainerStyle={styles.content}
      refreshControl={createSbRefreshControl({ colors, isRefreshing: isPullRefreshing, onRefresh: onPullRefresh })}
    />
  );

  /** 소식이 없을 때: 로딩 뼈대 / 오류 / 빈 상태 */
  function renderListState() {
    if (articlePagesQuery.isPending) return <SbLoadingSkeleton variant={skeletonVariant} />;
    if (articlePagesQuery.isError) {
      const failure = toAppFailure(articlePagesQuery.error);
      return (
        <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => articlePagesQuery.refetch()} />
      );
    }
    return (
      <SbEmptyState
        illustration="feedEmpty"
        title={emptyTitle}
        description={emptyDescription}
        actionLabel={emptyAction?.label}
        onActionPress={emptyAction?.onPress}
      />
    );
  }
}

/** 칸 키: 소식은 id, 광고는 자리 번호 */
function toCellKey(cell: FeedCell<ArticleListCell>): string {
  return cell.kind === 'ad' ? `ad-${cell.adSlotIndex}` : cell.item.rowView.id;
}

const styles = StyleSheet.create({
  // 빈 상태·오류가 남은 높이 가운데에 오도록, 마지막 소식이 탭바에 붙지 않게
  content: { flexGrow: 1, paddingBottom: sbSpacing.large },
});
