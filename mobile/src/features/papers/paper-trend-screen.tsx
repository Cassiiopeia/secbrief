import { router, useLocalSearchParams } from 'expo-router';
import { ScrollView, StyleSheet, View } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import type { PaperTrend } from '@/data/models/paper';
import {
  SbBriefParagraph,
  SbEmptyState,
  SbEntrance,
  SbErrorState,
  SbFilterChips,
  SbLoadingSkeleton,
  SbRatioRow,
  SbScreen,
  SbScreenHeader,
  SbSectionHeader,
  SbStatGroup,
  SbStatTile,
  sbSpacing,
} from '@/design';

import { goBackOrHome } from '../navigation/go-back-or-home';
import { PaperCardItem } from './paper-card-item';
import { toPaperCardView, toPaperTopicNameByCode } from './paper-card-view';
import {
  isPaperTrendEmpty,
  isPaperTrendWeekCollecting,
  toPaperTrendCollectingMessage,
  toPaperTrendTopicViews,
  toPaperTrendTotalDetail,
  toPaperWeekChipOptions,
  toPaperWeekRangeLabel,
} from './paper-trend-view';
import { usePaperTopics, usePaperTrend } from './use-paper-queries';

const SCREEN_TITLE = '주간 연구 흐름';
const BACK_ACCESSIBILITY_LABEL = '뒤로';
// 서버 오류 코드: 고른 주의 트렌드가 없음 (404)
const PAPER_TREND_NOT_FOUND_ERROR_CODE = 'PAPER_TREND_NOT_FOUND';

/**
 * 주간 연구 흐름 (탭 밖, #193): 주 고르기 칩 > 주 전체 타일(총 편수·지난주 대비) > 분야 막대 > 분야별 트렌드 단락·대표 논문
 * 주는 경로 파라미터 ?weekStartDate= (없으면 가장 최근 주). 로딩 뼈대 / 오류(에러 코드) / 정리한 주 없음
 */
export function PaperTrendScreen() {
  const { weekStartDate } = useLocalSearchParams<{ weekStartDate?: string }>();
  const paperTrendQuery = usePaperTrend(weekStartDate);

  return (
    <SbScreen>
      <SbScreenHeader title={SCREEN_TITLE} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <ScrollView contentContainerStyle={styles.content}>{renderContent()}</ScrollView>
    </SbScreen>
  );

  function renderContent() {
    if (paperTrendQuery.isPending) return <SbLoadingSkeleton variant="listRows" />;
    if (paperTrendQuery.isError) {
      const failure = toAppFailure(paperTrendQuery.error);
      // 없는 주는 다시 불러도 같음: 가장 최근 주로 가는 버튼
      if (failure.errorCode === PAPER_TREND_NOT_FOUND_ERROR_CODE) {
        return (
          <SbEmptyState
            illustration="notFound"
            title="이 주의 연구 흐름이 없어요"
            description="가장 최근 주를 보여 드릴게요."
            actionLabel="최근 주 보기"
            onActionPress={() => router.setParams({ weekStartDate: undefined })}
            errorCode={failure.errorCode}
          />
        );
      }
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => paperTrendQuery.refetch()} />;
    }
    if (isPaperTrendEmpty(paperTrendQuery.data)) {
      return (
        <SbEmptyState
          illustration="feedEmpty"
          title="아직 정리한 연구 흐름이 없어요"
          description="한 주가 지나면 분야별 연구 흐름을 정리해 드릴게요."
        />
      );
    }
    return <PaperTrendContent trend={paperTrendQuery.data} />;
  }
}

/** 트렌드 본문: 주 고르기 > 주 전체 타일 > 분야 막대 > 분야별 구역(단락 + 대표 논문), 0편 주는 주 고르기 > 모으는 중 안내 */
function PaperTrendContent({ trend }: { trend: PaperTrend }) {
  const weekChipOptions = toPaperWeekChipOptions(trend.availableWeekStartDates);
  const selectedWeekStartDate = trend.weekStartDateValue ?? weekChipOptions[0]?.value ?? '';

  return (
    <View>
      {weekChipOptions.length > 1 && (
        <View style={styles.weekChips}>
          <SbFilterChips
            options={weekChipOptions}
            selectedValue={selectedWeekStartDate}
            tone="quiet"
            onSelected={(selectedDate) => router.setParams({ weekStartDate: selectedDate })}
          />
        </View>
      )}
      {isPaperTrendWeekCollecting(trend) ? (
        <SbEmptyState
          illustration="feedEmpty"
          title={toPaperTrendCollectingMessage(trend)}
          description="모이면 분야별 연구 흐름을 보여 드릴게요."
        />
      ) : (
        <PaperTrendWeekBody trend={trend} />
      )}
    </View>
  );
}

/** 주 1개 본문: 주 전체 타일 > 분야 막대 > 분야별 구역 (논문 있는 분야만) */
function PaperTrendWeekBody({ trend }: { trend: PaperTrend }) {
  const topicNameByCode = toPaperTopicNameByCode(usePaperTopics().data);
  const topicViews = toPaperTrendTopicViews(trend);
  const now = new Date();

  return (
    <View>
      <View style={styles.totalTile}>
        <SbStatGroup>
        <SbStatTile
          label={toPaperWeekRangeLabel(trend) ?? ''}
          value={{ countTarget: trend.totalPaperCount, countUnit: '편' }}
          detail={toPaperTrendTotalDetail(trend)}
          tone="feature"
        />
        </SbStatGroup>
      </View>
      <SbSectionHeader title="분야별 논문 수" />
      {topicViews.map((topicView, topicIndex) => (
        <SbEntrance key={topicView.topicCode} order={topicIndex}>
          <SbRatioRow
            leadingLabel={String(topicIndex + 1)}
            title={topicView.topicName}
            valueLabel={topicView.countLabel}
            change={topicView.change}
            ratio={topicView.ratio}
            order={topicIndex}
            accessibilityLabel={`${topicIndex + 1}위 ${topicView.topicName}, ${topicView.detail}`}
          />
        </SbEntrance>
      ))}
      {topicViews.map((topicView) => (
        <View key={topicView.topicCode}>
          <SbSectionHeader title={topicView.topicName} caption={topicView.detail} />
          {topicView.trendSummary !== undefined && (
            <View style={styles.paragraph}>
              <SbBriefParagraph text={topicView.trendSummary} />
            </View>
          )}
          {topicView.representativePapers.map((card) => (
            <PaperCardItem key={card.id} cardView={toPaperCardView(card, topicNameByCode, now)} density="compact" />
          ))}
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  content: { flexGrow: 1, paddingBottom: sbSpacing.large },
  weekChips: { paddingBottom: sbSpacing.small },
  totalTile: { flexDirection: 'row', paddingHorizontal: sbSpacing.tileHorizontal },
  paragraph: { paddingHorizontal: sbSpacing.pageHorizontal, paddingBottom: sbSpacing.small },
});
