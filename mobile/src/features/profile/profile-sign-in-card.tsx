import { StyleSheet, View } from 'react-native';

import { SbIconEmblem, SbNumberedList, SbText, type SbColors, sbRadius, sbSpacing, useSbStyles, useSbTheme } from '@/design';

import { SignInButtonList } from '../account/sign-in-button-list';
import { PROFILE_TEXTS } from './profile-texts';

/** 로그아웃 상태 안내 카드: 그림 > 로그인하면 이렇게 써요 > 번호 3줄 > 로그인 버튼 */
export function ProfileSignInCard() {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.card}>
      <SbIconEmblem iconName="bookmark" />
      <View accessibilityRole="header">
        <SbText variant="headline" color={colors.label}>
          {PROFILE_TEXTS.signInCardTitle}
        </SbText>
      </View>
      <SbNumberedList items={[...PROFILE_TEXTS.signInBenefits]} />
      <View>
        <SignInButtonList />
      </View>
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    card: {
      gap: sbSpacing.medium,
      marginHorizontal: sbSpacing.tileHorizontal,
      padding: sbSpacing.large,
      paddingBottom: sbSpacing.small,
      borderRadius: sbRadius.tile,
      backgroundColor: colors.surface,
    },
  });
