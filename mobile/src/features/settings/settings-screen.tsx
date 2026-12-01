import { ScrollView, StyleSheet } from 'react-native';

import { SbMasthead, SbScreen, createSbRefreshControl, sbSpacing, useSbTheme } from '@/design';

import { usePullRefresh } from '../articles/use-pull-refresh';
import { useTabMastheadActions } from '../notifications/use-tab-masthead-actions';
import { SettingsSections } from './settings-sections';
import { useCollectSourceStatuses } from './use-collect-source-statuses';

const MASTHEAD_TITLE_LINES = ['더보기'];

/** 더보기 탭: 머리 > 설정 내용(알림 > 문의 > 앱 정보). 당겨서 수집 출처 상태 새로고침 */
export function SettingsScreen() {
  const mastheadActions = useTabMastheadActions();
  const { colors } = useSbTheme();
  const sourceStatusesQuery = useCollectSourceStatuses();
  const { isPullRefreshing, onPullRefresh } = usePullRefresh(sourceStatusesQuery.refetch);

  return (
    <SbScreen>
      <ScrollView
        contentContainerStyle={styles.content}
        refreshControl={createSbRefreshControl({ colors, isRefreshing: isPullRefreshing, onRefresh: onPullRefresh })}>
        <SbMasthead titleLines={MASTHEAD_TITLE_LINES} actions={mastheadActions} />
        <SettingsSections />
      </ScrollView>
    </SbScreen>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
});
