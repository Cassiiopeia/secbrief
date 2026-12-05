import { ScrollView, StyleSheet } from 'react-native';

import { SbScreen, SbScreenHeader, sbSpacing } from '@/design';

import { goBackOrHome } from '../navigation/go-back-or-home';
import { SettingsSections } from './settings-sections';

const SCREEN_TITLE = '설정';
const BACK_ACCESSIBILITY_LABEL = '뒤로';

/** 탭 밖 설정 화면: 뒤로 머리 > 설정 내용. 프로필 톱니에서 여는 자리 (#127, 더보기 탭과 같은 내용) */
export function AppSettingsScreen() {
  return (
    <SbScreen>
      <SbScreenHeader title={SCREEN_TITLE} backAccessibilityLabel={BACK_ACCESSIBILITY_LABEL} onBackPress={goBackOrHome} />
      <ScrollView contentContainerStyle={styles.content}>
        <SettingsSections />
      </ScrollView>
    </SbScreen>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
});
