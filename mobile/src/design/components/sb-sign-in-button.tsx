import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { StyleSheet, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbGoogleLogoColors, sbMaximumLines, sbRadius, sbSize, sbSpacing } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbSignInButtonProps {
  /** apple 검정(다크 흰색) 바탕, google 흰 바탕 테두리(다크 어두운 바탕) */
  provider: 'apple' | 'google';
  /** 예: Apple로 계속하기 */
  label: string;
  onPress: () => void;
}

const LOGO_SIZE = 18;
const GOOGLE_BORDER_WIDTH = 1;
// Google "G" 로고 원본 좌표계 (48x48, Google 로그인 가이드 자산)
const GOOGLE_LOGO_VIEW_BOX = '0 0 48 48';

/** 로그인 버튼 2종 (#127): 같은 높이·모서리, 로고 + 글자 가운데. 색은 각 사 가이드 (토큰 appleSignIn*·googleSignIn*) */
export function SbSignInButton({ provider, label, onPress }: SbSignInButtonProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isApple = provider === 'apple';
  return (
    <SbPressable accessibilityLabel={label} onPress={onPress}>
      <View style={[styles.button, isApple ? styles.appleButton : styles.googleButton]}>
        {isApple ? <MaterialCommunityIcons name="apple" size={LOGO_SIZE} color={colors.appleSignInLabel} /> : <GoogleLogo />}
        <SbText variant="button" color={isApple ? colors.appleSignInLabel : colors.googleSignInLabel} numberOfLines={sbMaximumLines.singleLine}>
          {label}
        </SbText>
      </View>
    </SbPressable>
  );
}

/** Google "G" 4색 로고 (가이드 자산 경로 그대로) */
function GoogleLogo() {
  return (
    <Svg width={LOGO_SIZE} height={LOGO_SIZE} viewBox={GOOGLE_LOGO_VIEW_BOX}>
      <Path
        fill={sbGoogleLogoColors.red}
        d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"
      />
      <Path
        fill={sbGoogleLogoColors.blue}
        d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"
      />
      <Path
        fill={sbGoogleLogoColors.yellow}
        d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"
      />
      <Path
        fill={sbGoogleLogoColors.green}
        d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"
      />
    </Svg>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    button: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'center',
      gap: sbSpacing.small,
      minHeight: sbSize.minimumTouchTarget + sbSpacing.extraSmall,
      paddingHorizontal: sbSpacing.large,
      borderRadius: sbRadius.button,
    },
    appleButton: { backgroundColor: colors.appleSignInBackground },
    googleButton: { backgroundColor: colors.googleSignInBackground, borderWidth: GOOGLE_BORDER_WIDTH, borderColor: colors.googleSignInBorder },
  });
