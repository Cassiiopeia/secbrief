import { Platform, type TextStyle, useWindowDimensions } from 'react-native';

import { type SbTextVariant, sbTypography, toSbEffectiveFontScale, toSbMaximumFontScale } from '../tokens';

/** 글자 토큰이 지금 그려지는 배율 (기기 글자 크기 설정, 바꾸면 다시 그림) */
export function useSbFontScale(variant: SbTextVariant): number {
  const { fontScale } = useWindowDimensions();
  return toSbEffectiveFontScale(fontScale, variant);
}

/**
 * 글자 확대를 OS 에 맡길지: Android 에서 기기 배율이 한도를 넘으면 false (RN 이 줄 높이만 한도 없이 키움, #469)
 * SbText 안에 겹친 Text 에도 같은 값 필요 (기본값 true 라 글자가 두 번 커짐)
 */
export function useSbAllowsFontScaling(variant: SbTextVariant, maximumScale = toSbMaximumFontScale(variant)): boolean {
  const { fontScale } = useWindowDimensions();
  return Platform.OS !== 'android' || fontScale <= maximumScale;
}

/** 확대를 끈 글의 크기: 글자·줄 높이·자간 × 한도 배율 */
export function toSbCappedTextSize(variant: SbTextVariant, maximumScale = toSbMaximumFontScale(variant)): TextStyle {
  const { fontSize, lineHeight, letterSpacing = 0 }: { fontSize: number; lineHeight: number; letterSpacing?: number } = sbTypography[variant];
  return { fontSize: fontSize * maximumScale, lineHeight: lineHeight * maximumScale, letterSpacing: letterSpacing * maximumScale };
}
