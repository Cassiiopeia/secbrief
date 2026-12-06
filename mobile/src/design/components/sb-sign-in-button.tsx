import MaterialCommunityIcons from '@expo/vector-icons/MaterialCommunityIcons';
import { Image } from 'expo-image';
import { StyleSheet, View } from 'react-native';
import Svg, { Path } from 'react-native-svg';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbGoogleLogoColors, sbMaximumLines, sbRadius, sbSize, sbSpacing } from '../tokens';
import { useSbArticleImageState } from './sb-article-image';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbSignInButtonProps {
  /** kakao 노란 바탕, apple 검정(다크 흰색) 바탕, google 흰 바탕 테두리(다크 어두운 바탕) */
  provider: 'kakao' | 'apple' | 'google';
  /** 예: Apple로 계속하기 */
  label: string;
  /** 오른쪽 위 말풍선 (예: 최근 로그인) */
  badgeLabel?: string;
  onPress: () => void;
}

const LOGO_SIZE = 18;
const GOOGLE_BORDER_WIDTH = 1;
// Google "G" 로고 원본 좌표계 (48x48, Google 로그인 가이드 자산)
const GOOGLE_LOGO_VIEW_BOX = '0 0 48 48';
const KAKAO_SYMBOL_VIEW_BOX = '0 0 18 18';

/** 로그인 버튼 3종 (#127·#239): 같은 높이·모서리, 로고 + 글자 가운데. 색은 각 사 가이드 (토큰 brandKakao*·appleSignIn*·googleSignIn*) */
export function SbSignInButton({ provider, label, badgeLabel, onPress }: SbSignInButtonProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const labelColors = { kakao: colors.brandKakaoLabel, apple: colors.appleSignInLabel, google: colors.googleSignInLabel };
  return (
    <SbPressable accessibilityLabel={badgeLabel === undefined ? label : `${label}, ${badgeLabel}`} onPress={onPress}>
      <View style={[styles.button, styles[provider]]}>
        {provider === 'kakao' && <KakaoSymbol color={colors.brandKakaoSymbol} />}
        {provider === 'apple' && <MaterialCommunityIcons name="apple" size={LOGO_SIZE} color={colors.appleSignInLabel} />}
        {provider === 'google' && <GoogleLogo />}
        <SbText variant="button" color={labelColors[provider]} numberOfLines={sbMaximumLines.singleLine}>
          {label}
        </SbText>
      </View>
      {badgeLabel !== undefined && (
        <View style={styles.badge} pointerEvents="none">
          <SbText variant="caption" color={colors.onAccent} numberOfLines={sbMaximumLines.singleLine}>
            {badgeLabel}
          </SbText>
        </View>
      )}
    </SbPressable>
  );
}

/** 카카오 말풍선 심볼 (카카오 로그인 버튼 가이드 모양) */
function KakaoSymbol({ color, size = LOGO_SIZE }: { color: string; size?: number }) {
  return (
    <Svg width={size} height={size} viewBox={KAKAO_SYMBOL_VIEW_BOX}>
      <Path
        fill={color}
        d="M9 1.5C4.31 1.5.5 4.46.5 8.1c0 2.34 1.56 4.39 3.91 5.56l-.99 3.65c-.09.32.28.58.56.39l4.38-2.9c.21.02.43.02.64.02 4.69 0 8.5-2.96 8.5-6.72S13.69 1.5 9 1.5z"
      />
    </Svg>
  );
}

/** Google "G" 4색 로고 (가이드 자산 경로 그대로) */
function GoogleLogo({ size = LOGO_SIZE }: { size?: number }) {
  return (
    <Svg width={size} height={size} viewBox={GOOGLE_LOGO_VIEW_BOX}>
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

/**
 * 계정 머리의 원형 아바타 (#241·#309): 프로필 사진, 없거나 불러오지 못하면 공급자 로고 (바탕·로고 색은 로그인 버튼과 같음)
 * 불러오는 동안은 아래의 로고가 보임, 읽기 도우미는 곁의 계정 이름으로
 */
export function SbProviderAvatar({ provider, imageUrl }: { provider: SbSignInButtonProps['provider']; imageUrl?: string }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const { shownImageUrl, onImageFailed } = useSbArticleImageState(imageUrl);
  return (
    <View style={[styles.avatar, styles[provider]]} accessible={false} importantForAccessibility="no-hide-descendants">
      {provider === 'kakao' && <KakaoSymbol color={colors.brandKakaoSymbol} size={sbSize.providerAvatarLogo} />}
      {provider === 'apple' && <MaterialCommunityIcons name="apple" size={sbSize.providerAvatarLogo} color={colors.appleSignInLabel} />}
      {provider === 'google' && <GoogleLogo size={sbSize.providerAvatarLogo} />}
      {shownImageUrl !== undefined && (
        <Image
          source={shownImageUrl}
          style={styles.avatarImage}
          contentFit="cover"
          cachePolicy="memory-disk"
          recyclingKey={shownImageUrl}
          onError={onImageFailed}
        />
      )}
    </View>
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
    // 버튼 위 모서리에 걸치는 말풍선
    badge: {
      position: 'absolute',
      top: -sbSpacing.small,
      right: sbSpacing.medium,
      paddingHorizontal: sbSpacing.small,
      borderRadius: sbRadius.button,
      backgroundColor: colors.accent,
    },
    avatar: {
      width: sbSize.providerAvatar,
      height: sbSize.providerAvatar,
      borderRadius: sbRadius.pill,
      alignItems: 'center',
      justifyContent: 'center',
      overflow: 'hidden',
    },
    avatarImage: { ...StyleSheet.absoluteFill, borderRadius: sbRadius.pill },
    kakao: { backgroundColor: colors.brandKakaoBackground },
    apple: { backgroundColor: colors.appleSignInBackground },
    google: { backgroundColor: colors.googleSignInBackground, borderWidth: GOOGLE_BORDER_WIDTH, borderColor: colors.googleSignInBorder },
  });
