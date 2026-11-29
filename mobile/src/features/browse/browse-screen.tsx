import { useLocalSearchParams } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { RESOURCE_NOT_FOUND_ERROR_CODE } from '@/core/error/app-failure';
import { toStartOfLocalWeek } from '@/core/format/briefing-date-formatter';
import type { InterestTag } from '@/data/models/alert-interest';
import { type SbBadgeContent, SbBadgeRow, SbFilterChips, SbScreen, SbScreenHeader, showSbToast, sbSpacing } from '@/design';

import { ArticleInfiniteList } from '../articles/article-infinite-list';
import { useArticlePages } from '../articles/use-article-pages';
import { useArticleListPullRefresh } from '../articles/use-article-list-pull-refresh';
import { useMarkArticlesRead, useReadArticleIds } from '../articles/use-read-articles';
import type { TagCatalogIndex } from '../catalog/tag-catalog-view';
import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { InterestPermissionNotice, InterestSubscribePill } from '../interests/interest-subscribe-controls';
import { INTEREST_TAG_KIND_LABELS } from '../interests/interest-subscription-texts';
import { TagViewPromptCard } from '../interests/tag-view-prompt-card';
import { useInterestSubscription } from '../interests/use-interest-subscription';
import { goBackOrHome } from '../navigation/go-back-or-home';
import { NotFoundState } from '../navigation/not-found-state';
import {
  BROWSE_QUICK_FILTER_OPTIONS,
  type BrowseQuickFilter,
  toBrowseEmptyView,
  toBrowseFilter,
  toBrowseSummaryView,
} from './browse-list-view';
import { BrowseSummaryLine } from './browse-summary-line';
import { type BrowseTarget, toBrowseTarget } from './browse-target';

const BACK_ACCESSIBILITY_LABEL = '뒤로';
const MARKED_ALL_READ_MESSAGE = '모두 읽음으로 표시했어요';

/**
 * 모아 보기 화면 (탭 밖): 머리(분야·생태계·제품이면 알림 받기 알약) > 종류 표시 > (권한 안내) > (3번째 볼 때 한 번 안내)
 * > 요약 줄(이번 주 N건 · 새 N건, 모두 읽음) > 빠른 거르기 > 목록(안 읽은 점, 제품 칩). 모르는 묶음이면 안내만 (#128)
 */
export function BrowseScreen() {
  const { browseKey } = useLocalSearchParams<{ browseKey: string }>();
  // 주제·관심 기술 이름은 카탈로그: 받으면 제목을 다시 그림
  const catalogIndex = useTagCatalogIndex();
  const browseTarget = toBrowseTarget(browseKey ?? '', catalogIndex);
  const interestTag = browseTarget?.interestTag;
  return (
    <SbScreen>
      <SbScreenHeader
        title={browseTarget?.title}
        backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL}
        onBackPress={goBackOrHome}
        trailing={interestTag !== undefined && <InterestSubscribePill tag={interestTag} />}
      />
      {browseTarget === undefined ? (
        <NotFoundState title="찾는 소식 묶음이 없어요" description="주소가 바뀌었거나 없어진 묶음이에요." errorCode={RESOURCE_NOT_FOUND_ERROR_CODE} />
      ) : (
        <BrowseArticleList key={browseKey} browseKey={browseKey ?? ''} browseTarget={browseTarget} catalogIndex={catalogIndex} />
      )}
    </SbScreen>
  );
}

/** 한 묶음의 무한 목록 (묶음 키·빠른 거르기별 캐시). 찾는 목록이라 조밀한 행으로만 보여 줌 */
function BrowseArticleList({ browseKey, browseTarget, catalogIndex }: { browseKey: string; browseTarget: BrowseTarget; catalogIndex: TagCatalogIndex }) {
  const [quickFilter, setQuickFilter] = useState<BrowseQuickFilter>('allDates');
  const weekStart = toStartOfLocalWeek(new Date());
  const articlePagesQuery = useArticlePages(['articles', 'browse', browseKey, quickFilter], toBrowseFilter(browseTarget.filter, quickFilter, weekStart));
  const { isPullRefreshing, onPullRefresh } = useArticleListPullRefresh(articlePagesQuery);
  const readArticleIds = useReadArticleIds();
  const markArticlesRead = useMarkArticlesRead();
  const subscription = useInterestSubscription(browseTarget.interestTag);

  const items = (articlePagesQuery.data?.pages ?? []).flatMap((page) => page.items);
  const summary = toBrowseSummaryView(items, readArticleIds, weekStart, articlePagesQuery.hasNextPage);
  const emptyView = toBrowseEmptyView(browseTarget.title, quickFilter, {
    isSubscribable: subscription.isAvailable,
    isSubscribed: subscription.isSubscribed,
  });
  const onMarkAllReadPressed = () => {
    if (summary === undefined) return;
    markArticlesRead(summary.unreadArticleIds);
    showSbToast(MARKED_ALL_READ_MESSAGE);
  };

  const listHeader = (
    <View>
      {browseTarget.interestTag !== undefined && <InterestTagKindBadges interestTag={browseTarget.interestTag} catalogIndex={catalogIndex} />}
      <InterestPermissionNotice />
      {browseTarget.interestTag !== undefined && <TagViewPromptCard tag={browseTarget.interestTag} />}
      {summary !== undefined && <BrowseSummaryLine summary={summary} onMarkAllReadPressed={onMarkAllReadPressed} />}
      <SbFilterChips options={BROWSE_QUICK_FILTER_OPTIONS} selectedValue={quickFilter} onSelected={setQuickFilter} tone="quiet" />
    </View>
  );

  return (
    <ArticleInfiniteList
      articlePagesQuery={articlePagesQuery}
      listPurpose="lookup"
      skeletonVariant="articleRows"
      listHeader={listHeader}
      emptyTitle={emptyView.title}
      emptyDescription={emptyView.description}
      emptyAction={
        emptyView.actionLabel === undefined
          ? undefined
          : { label: emptyView.actionLabel, onPress: emptyView.action === 'subscribe' ? subscription.toggle : () => setQuickFilter('allDates') }
      }
      isPullRefreshing={isPullRefreshing}
      onPullRefresh={onPullRefresh}
      hasUnreadDots
      hasProductChips={browseTarget.interestTag?.kind !== 'PRODUCT'}
    />
  );
}

/** 종류 표시 (제품 화면은 제품 + 그 제품의 분야, 분야·생태계는 종류만) */
function InterestTagKindBadges({ interestTag, catalogIndex }: { interestTag: InterestTag; catalogIndex: TagCatalogIndex }) {
  const productFieldName = interestTag.kind === 'PRODUCT' ? catalogIndex.findTag('FIELD', catalogIndex.findTag('PRODUCT', interestTag.code)?.fieldCode)?.shortName : undefined;
  const badges: SbBadgeContent[] = [
    { label: INTEREST_TAG_KIND_LABELS[interestTag.kind], tone: 'neutral' },
    ...(productFieldName === undefined ? [] : [{ label: productFieldName, tone: 'neutral' as const }]),
  ];
  return (
    <View style={styles.kindBadges}>
      <SbBadgeRow badges={badges} />
    </View>
  );
}

const styles = StyleSheet.create({
  kindBadges: { paddingHorizontal: sbSpacing.pageHorizontal, paddingBottom: sbSpacing.small },
});
