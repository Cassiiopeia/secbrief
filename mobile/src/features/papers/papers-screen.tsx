import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import {
  SbEmptyState,
  SbErrorState,
  SbFilterChips,
  SbListEntrance,
  SbLoadingSkeleton,
  SbMasthead,
  SbScreen,
  SbSectionHeader,
  SbVirtualList,
  createSbRefreshControl,
  sbSpacing,
  useSbTheme,
} from '@/design';

import { usePullRefresh } from '../articles/use-pull-refresh';
import { useTabMastheadActions } from '../notifications/use-tab-masthead-actions';
import { PaperCardItem } from './paper-card-item';
import { toPaperCardView, toPaperTopicNameByCode } from './paper-card-view';
import { PaperTopicSubscribeLine } from './paper-topic-subscribe-line';
import { PaperTrendSection } from './paper-trend-section';
import { usePaperPages, usePaperTopics, usePaperTrend } from './use-paper-queries';

const MASTHEAD_TITLE_LINES = ['논문'];
// 분야 칩 "전체" 값 (서버 분야 code 는 영어 대문자라 겹치지 않음)
const ALL_TOPICS_VALUE = 'all';
// 다음 페이지를 불러오는 동안 목록 끝 뼈대 행 수
const NEXT_PAGE_SKELETON_ROW_COUNT = 2;

/**
 * 논문 탭 (#193): 머리 > 주간 연구 흐름 > 분야 칩(서버 분야) > 묶음 알림 알약 > 최신 논문 무한 목록(cursor)
 * 목록 상태(로딩·오류·빈 상태)는 목록 자리에만 보여 위 구역은 그대로 남음. 당겨서 목록·흐름 새로고침
 */
export function PapersScreen() {
  const { colors } = useSbTheme();
  const mastheadActions = useTabMastheadActions();
  const [selectedTopicValue, setSelectedTopicValue] = useState(ALL_TOPICS_VALUE);
  const topicCode = selectedTopicValue === ALL_TOPICS_VALUE ? undefined : selectedTopicValue;
  const paperTopicsQuery = usePaperTopics();
  const paperTrendQuery = usePaperTrend();
  const paperPagesQuery = usePaperPages(topicCode);
  const { isPullRefreshing, onPullRefresh } = usePullRefresh(() =>
    Promise.all([paperPagesQuery.refetch(), paperTrendQuery.refetch(), paperTopicsQuery.refetch()]),
  );

  const now = new Date();
  const topicNameByCode = toPaperTopicNameByCode(paperTopicsQuery.data);
  const cardViews = (paperPagesQuery.data?.pages ?? []).flatMap((page) => page.items).map((card) => toPaperCardView(card, topicNameByCode, now));
  const topicOptions = [
    { value: ALL_TOPICS_VALUE, label: '전체' },
    ...(paperTopicsQuery.data ?? []).map((topic) => ({ value: topic.code, label: topic.name })),
  ];

  const onEndReached = () => {
    if (paperPagesQuery.hasNextPage && !paperPagesQuery.isFetchingNextPage) void paperPagesQuery.fetchNextPage();
  };

  return (
    <SbScreen>
      <SbVirtualList
        data={cardViews}
        keyExtractor={(cardView) => cardView.id}
        renderItem={({ item: cardView, index }) => (
          <SbListEntrance itemIndex={index}>
            <PaperCardItem cardView={cardView} />
          </SbListEntrance>
        )}
        ListHeaderComponent={
          <View>
            <SbMasthead titleLines={MASTHEAD_TITLE_LINES} actions={mastheadActions} />
            <PaperTrendSection paperTrendQuery={paperTrendQuery} />
            <SbSectionHeader title="최신 논문" caption="AI가 초록을 한국어로 요약했어요" />
            {/* 분야를 못 받아도 전체 칩 하나로 목록은 보임 */}
            <View style={styles.chips}>
              <SbFilterChips options={topicOptions} selectedValue={selectedTopicValue} onSelected={setSelectedTopicValue} />
            </View>
            <PaperTopicSubscribeLine topicCode={topicCode} />
          </View>
        }
        ListEmptyComponent={renderListState()}
        ListFooterComponent={
          paperPagesQuery.isFetchingNextPage ? <SbLoadingSkeleton variant="listRows" rowCount={NEXT_PAGE_SKELETON_ROW_COUNT} /> : undefined
        }
        onEndReached={onEndReached}
        contentContainerStyle={styles.content}
        refreshControl={createSbRefreshControl({ colors, isRefreshing: isPullRefreshing, onRefresh: onPullRefresh })}
      />
    </SbScreen>
  );

  /** 논문이 없을 때: 로딩 뼈대 / 오류(에러 코드) / 빈 상태(분야를 골랐으면 전체 보기) */
  function renderListState() {
    if (paperPagesQuery.isPending) return <SbLoadingSkeleton variant="listRows" />;
    if (paperPagesQuery.isError) {
      const failure = toAppFailure(paperPagesQuery.error);
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => paperPagesQuery.refetch()} />;
    }
    const isTopicSelected = topicCode !== undefined;
    return (
      <SbEmptyState
        illustration="feedEmpty"
        title={isTopicSelected ? '이 분야에 모은 논문이 아직 없어요' : '아직 모은 논문이 없어요'}
        description="새 논문이 올라오면 여기에 보여 드릴게요."
        actionLabel={isTopicSelected ? '전체 보기' : undefined}
        onActionPress={isTopicSelected ? () => setSelectedTopicValue(ALL_TOPICS_VALUE) : undefined}
      />
    );
  }
}

const styles = StyleSheet.create({
  // 빈 상태·오류가 남은 높이 가운데에 오도록, 마지막 카드가 탭바에 붙지 않게
  content: { flexGrow: 1, paddingBottom: sbSpacing.large },
  chips: { paddingBottom: sbSpacing.small },
});
