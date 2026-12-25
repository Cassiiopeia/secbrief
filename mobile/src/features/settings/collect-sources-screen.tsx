import { ScrollView, StyleSheet } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import {
  SbEntrance,
  SbErrorState,
  SbListRow,
  SbRowGroup,
  SbLoadingSkeleton,
  SbScreen,
  SbScreenHeader,
  SbSectionHeader,
  createSbRefreshControl,
  sbSpacing,
  useSbTheme,
} from '@/design';

import { usePullRefresh } from '../articles/use-pull-refresh';
import { goBackOrHome } from '../navigation/go-back-or-home';
import { toSourceStatusRowView, toSourceStatusSummaryView } from './settings-view-state';
import { useCollectSourceStatuses } from './use-collect-source-statuses';

const SCREEN_TITLE = '수집 출처';
const BACK_ACCESSIBILITY_LABEL = '뒤로';
// 로딩 뼈대 행 수
const SOURCE_SKELETON_ROW_COUNT = 6;

/** 수집 출처 화면 (탭 밖, #230): 요약 머리(N곳 모두 정상 / M곳 지연) > 출처별 지역·종류·마지막 갱신. 로딩 / 오류(에러 코드). 당겨서 새로고침 */
export function CollectSourcesScreen() {
  const { colors } = useSbTheme();
  const sourceStatusesQuery = useCollectSourceStatuses();
  const { isPullRefreshing, onPullRefresh } = usePullRefresh(sourceStatusesQuery.refetch);

  return (
    <SbScreen>
      <SbScreenHeader title={SCREEN_TITLE} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <ScrollView
        contentContainerStyle={styles.content}
        refreshControl={createSbRefreshControl({ colors, isRefreshing: isPullRefreshing, onRefresh: onPullRefresh })}>
        {renderContent()}
      </ScrollView>
    </SbScreen>
  );

  function renderContent() {
    if (sourceStatusesQuery.isPending) return <SbLoadingSkeleton variant="listRows" rowCount={SOURCE_SKELETON_ROW_COUNT} />;
    if (sourceStatusesQuery.isError) {
      const failure = toAppFailure(sourceStatusesQuery.error);
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => sourceStatusesQuery.refetch()} />;
    }
    const now = new Date();
    const summaryView = toSourceStatusSummaryView(sourceStatusesQuery.data);
    return (
      <SbEntrance order={0}>
        <SbSectionHeader title={summaryView.detail} />
        <SbRowGroup>
        {sourceStatusesQuery.data.map((status) => {
          const rowView = toSourceStatusRowView(status, now);
          return <SbListRow key={rowView.code} title={rowView.title} detail={rowView.detail} accessibilityLabel={`${rowView.title}, ${rowView.detail}`} />;
        })}
        </SbRowGroup>
      </SbEntrance>
    );
  }
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
});
