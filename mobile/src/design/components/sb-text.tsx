import type { ReactNode } from 'react';
import { Platform, StyleSheet, Text, type TextStyle } from 'react-native';

import { useSbAllowsFontScaling } from '../theme/use-sb-font-scale';
import { type SbTextVariant, sbFontFamily, sbTypography, toSbMaximumFontScale } from '../tokens';
import { type SbMonoHangulWeight, toMonoHangulWeight, toMonoTextRuns } from './sb-mono-hangul-runs';

interface SbTextProps {
  variant: SbTextVariant;
  /** SbColors 의 값 */
  color: string;
  children: ReactNode;
  numberOfLines?: number;
  isCentered?: boolean;
  /** 밑줄 (알림 막대 동작 버튼·글자 링크) */
  isUnderlined?: boolean;
}

// 글자 사이에 넣으면 그 자리에서 줄이 끊기지 않는 보이지 않는 문자 (WORD JOINER)
const WORD_JOINER = '⁠';
// 줄을 바꿀 수 있는 보이지 않는 자리 (ZERO WIDTH SPACE)
const ZERO_WIDTH_SPACE = '\u200B';
const HANGUL_PATTERN = /[가-힣]/;
// 말줄임 기호(… 또는 점 3개 이상) 바로 뒤에 글자가 붙어 있는 자리 (예: 개최...AI)
const ELLIPSIS_BEFORE_TEXT_PATTERN = /(…|\.{3,})(?=\S)/g;

/** 말줄임 기호 뒤에 줄바꿈 자리 넣기 (낱말 단위 줄바꿈이 '개최...AI' 를 한 낱말로 묶지 않게) */
function toBreakableAfterEllipsis(text: string): string {
  return text.replace(ELLIPSIS_BEFORE_TEXT_PATTERN, `$1${ZERO_WIDTH_SPACE}`);
}

/**
 * 한글 낱말이 줄 끝에서 쪼개지지 않게 하는 글 변환 (Android 전용: 낱말 안 글자 사이에 WORD JOINER)
 * iOS 는 lineBreakStrategyIOS, 웹은 word-break: keep-all 로 처리해 글을 건드리지 않는다
 */
function toUnbrokenKoreanWords(text: string): string {
  if (Platform.OS !== 'android') return text;
  // 낱말 경계 2개: 빈칸, 말줄임 뒤 줄바꿈 자리
  return text
    .split(ZERO_WIDTH_SPACE)
    .map((segment) =>
      segment
        .split(' ')
        .map((word) => (HANGUL_PATTERN.test(word) ? Array.from(word).join(WORD_JOINER) : word))
        .join(' '),
    )
    .join(ZERO_WIDTH_SPACE);
}

/**
 * 글 > 그릴 내용: 말줄임 뒤 줄바꿈 자리 > (고정폭 글꼴이면 한글 덩어리만 비례폭 글꼴로 감싼 안쪽 글) > 한글 낱말 단위 줄바꿈
 * hangulWeight: 고정폭 글자의 한글 굵기 (없으면 글 그대로)
 */
function toTextContent(text: string, hangulWeight: SbMonoHangulWeight | undefined, allowsFontScaling: boolean): ReactNode {
  const breakableText = toBreakableAfterEllipsis(text);
  if (hangulWeight === undefined) return toUnbrokenKoreanWords(breakableText);
  return toMonoTextRuns(breakableText).map((run, runIndex) =>
    run.isHangul ? (
      <Text key={runIndex} allowFontScaling={allowsFontScaling} style={hangulRunStyles[hangulWeight]}>
        {toUnbrokenKoreanWords(run.text)}
      </Text>
    ) : (
      run.text
    ),
  );
}

// 웹 전용 CSS 값이라 React Native 타입에 없음
const webKeepAllStyle = { wordBreak: 'keep-all' } as unknown as TextStyle;

/** 확대를 끈 글의 크기: 글자·줄 높이·자간 × 한도 배율 */
function toCappedTextSize(variant: SbTextVariant): TextStyle {
  const { fontSize, lineHeight, letterSpacing = 0 }: { fontSize: number; lineHeight: number; letterSpacing?: number } = sbTypography[variant];
  const scale = toSbMaximumFontScale(variant);
  return { fontSize: fontSize * scale, lineHeight: lineHeight * scale, letterSpacing: letterSpacing * scale };
}

/**
 * 앱 공통 글자: 글자 토큰 + 색 + 한글 낱말 단위 줄바꿈(말줄임 기호 뒤는 줄바꿈 허용). 화면은 Text 를 직접 쓰지 않고 이것만 쓴다
 */
export function SbText({ variant, color, children, numberOfLines, isCentered = false, isUnderlined = false }: SbTextProps) {
  const allowsFontScaling = useSbAllowsFontScaling(variant);
  const content =
    typeof children === 'string' ? toTextContent(children, toMonoHangulWeight(sbTypography[variant].fontFamily), allowsFontScaling) : children;
  return (
    <Text
      numberOfLines={numberOfLines}
      lineBreakStrategyIOS="hangul-word"
      // 글자 크기 확대는 받되 자리가 깨지지 않는 한도까지
      maxFontSizeMultiplier={toSbMaximumFontScale(variant)}
      allowFontScaling={allowsFontScaling}
      // 색은 토큰 값을 그대로 받는 유일한 자리 (규칙 예외: eslint.config.js)
      style={[
        sbTypography[variant],
        !allowsFontScaling && toCappedTextSize(variant),
        styles.base,
        isCentered && styles.centered,
        isUnderlined && styles.underlined,
        { color },
      ]}>
      {content}
    </Text>
  );
}

// 고정폭 글자 안 한글 덩어리 글꼴 (자간은 바깥 글자 그대로)
const hangulRunStyles = StyleSheet.create({
  regular: { fontFamily: sbFontFamily.sansRegular },
  bold: { fontFamily: sbFontFamily.sansBold },
});

const styles = StyleSheet.create({
  base: Platform.OS === 'web' ? webKeepAllStyle : {},
  centered: { textAlign: 'center' },
  underlined: { textDecorationLine: 'underline' },
});
