import { ScrollView, StyleSheet } from 'react-native';

import { SbScreen, SbScreenHeader, createSbRefreshControl, sbSpacing, useSbTheme } from '@/design';

import { usePullRefresh } from '../articles/use-pull-refresh';
import { goBackOrHome } from '../navigation/go-back-or-home';
import { SettingsSections } from './settings-sections';
import { useCollectSourceStatuses } from './use-collect-source-statuses';

const SCREEN_TITLE = '설정';
const BACK_ACCESSIBILITY_LABEL = '뒤로';

/** 설정 화면 (탭 밖, 프로필 톱니·알림 버튼·공지 앱 경로에서 엶 #241): 뒤로 머리 > 설정 내용. 당겨서 수집 출처 상태 새로고침 */
export function SettingsScreen() {
  const { colors } = useSbTheme();
  const sourceStatusesQuery = useCollectSourceStatuses();
  const { isPullRefreshing, onPullRefresh } = usePullRefresh(sourceStatusesQuery.refetch);

  return (
    <SbScreen>
      <SbScreenHeader title={SCREEN_TITLE} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <ScrollView
        contentContainerStyle={styles.content}
        refreshControl={createSbRefreshControl({ colors, isRefreshing: isPullRefreshing, onRefresh: onPullRefresh })}>
        <SettingsSections />
      </ScrollView>
    </SbScreen>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
});
