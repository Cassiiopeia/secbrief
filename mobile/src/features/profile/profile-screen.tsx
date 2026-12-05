import { router } from 'expo-router';
import { ScrollView, StyleSheet } from 'react-native';

import { SbMasthead, SbScreen, createSbRefreshControl, sbSpacing, useSbTheme } from '@/design';

import { useSignedInAccount } from '../account/account-session';
import { useIsAccountFeatureAvailable } from '../account/use-sign-in-options';
import { APP_ROUTES } from '../navigation/app-routes';
import { ProfileAccountSection } from './profile-account-section';
import { ProfileRecentSection } from './profile-recent-section';
import { ProfileSignInCard } from './profile-sign-in-card';
import { PROFILE_TEXTS } from './profile-texts';
import { useProfileRefresh } from './use-profile-refresh';

const SETTINGS_ACTIONS = [
  { iconName: 'settings' as const, accessibilityLabel: PROFILE_TEXTS.settingsAccessibilityLabel, onPress: () => router.push(APP_ROUTES.settings) },
];

/**
 * 프로필 탭 (#241, 설계 §7): 머리(톱니 > 설정) > 로그인: 계정·저장·좋아요·관심 / 로그아웃: 로그인 안내 > 최근 본 소식
 * 계정 기능이 닫혀 있으면 로그인 안내 없이 최근 본 소식만
 */
export function ProfileScreen() {
  const { colors } = useSbTheme();
  const signedInAccount = useSignedInAccount();
  const isAccountFeatureAvailable = useIsAccountFeatureAvailable();
  const { isPullRefreshing, onPullRefresh } = useProfileRefresh();

  return (
    <SbScreen>
      <ScrollView
        contentContainerStyle={styles.content}
        refreshControl={createSbRefreshControl({ colors, isRefreshing: isPullRefreshing, onRefresh: onPullRefresh })}>
        <SbMasthead title={PROFILE_TEXTS.screenTitle} actions={SETTINGS_ACTIONS} />
        {signedInAccount !== undefined ? (
          <ProfileAccountSection account={signedInAccount} />
        ) : (
          isAccountFeatureAvailable && <ProfileSignInCard />
        )}
        <ProfileRecentSection shouldShowEmptyState={!isAccountFeatureAvailable} />
      </ScrollView>
    </SbScreen>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
});
