import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import {
  SbBriefParagraph,
  SbEntrance,
  SbInlineErrorState,
  SbInlineNotice,
  SbLoadingSkeleton,
  SbRatioRow,
  SbSectionHeader,
  sbSpacing,
} from '@/design';

import { toPaperTrendRoute } from '../navigation/app-routes';
import {
  isPaperTrendEmpty,
  isPaperTrendWeekCollecting,
  toPaperTrendCollectingMessage,
  toPaperTrendTopicViews,
  toPaperWeekRangeLabel,
} from './paper-trend-view';
import type { usePaperTrend } from './use-paper-queries';

const SECTION_TITLE = '주간 연구 흐름';
// 탭에서 보이는 분야 수 (나머지는 트렌드 화면에서)
const VISIBLE_TOPIC_COUNT = 3;
// 로딩 뼈대 행 수 (보이는 분야 수와 같게)
const SKELETON_ROW_COUNT = VISIBLE_TOPIC_COUNT;

/**
 * 논문 탭 위 주간 연구 흐름: 구역 제목(기간 · 총 편수) > 많은 분야 3개 막대(지난주 대비 증감) > 1위 분야 트렌드 단락
 * 로딩 뼈대 / 오류(에러 코드·다시 시도) / 아직 정리한 주 없음·모으는 중(0편) 한 줄 안내. 자세히 보기 > 트렌드 화면
 */
export function PaperTrendSection({ paperTrendQuery }: { paperTrendQuery: ReturnType<typeof usePaperTrend> }) {
  if (paperTrendQuery.isPending) {
    return (
      <View>
        <SbSectionHeader title={SECTION_TITLE} />
        <SbLoadingSkeleton variant="listRows" rowCount={SKELETON_ROW_COUNT} />
      </View>
    );
  }
  if (paperTrendQuery.isError) {
    const failure = toAppFailure(paperTrendQuery.error);
    return (
      <View>
        <SbSectionHeader title={SECTION_TITLE} />
        <SbInlineErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => paperTrendQuery.refetch()} />
      </View>
    );
  }
  const trend = paperTrendQuery.data;
  if (isPaperTrendEmpty(trend)) {
    return (
      <View>
        <SbSectionHeader title={SECTION_TITLE} />
        <SbInlineNotice message="한 주가 지나면 분야별 연구 흐름을 정리해 드릴게요." />
      </View>
    );
  }
  // 0편 주: 빈 막대 대신 한 줄 안내 (#209)
  if (isPaperTrendWeekCollecting(trend)) {
    return (
      <View>
        <SbSectionHeader title={SECTION_TITLE} />
        <SbInlineNotice message={toPaperTrendCollectingMessage(trend)} />
      </View>
    );
  }
  const topicViews = toPaperTrendTopicViews(trend);
  const leadingTrendSummary = topicViews.find((topicView) => topicView.trendSummary !== undefined)?.trendSummary;
  return (
    <View>
      <SbSectionHeader
        title={SECTION_TITLE}
        caption={`${toPaperWeekRangeLabel(trend)} · 논문 ${trend.totalPaperCount}편`}
        action={{ label: '자세히 보기', accessibilityLabel: '주간 연구 흐름 자세히 보기', onPress: () => router.push(toPaperTrendRoute()) }}
      />
      {topicViews.slice(0, VISIBLE_TOPIC_COUNT).map((topicView, topicIndex) => (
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
      {leadingTrendSummary !== undefined && (
        <View style={styles.paragraph}>
          <SbBriefParagraph text={leadingTrendSummary} />
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  paragraph: { paddingHorizontal: sbSpacing.pageHorizontal, paddingTop: sbSpacing.small },
});
