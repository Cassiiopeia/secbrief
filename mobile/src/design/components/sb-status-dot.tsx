import { StyleSheet, View } from 'react-native';

import { useSbStyles } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize } from '../tokens';

/** 상태 점 색조: urgent 긴급·새 것(민트·보라), feature 1위·강조(보라), critical 악용 중(빨강) */
export type SbStatusDotTone = 'urgent' | 'feature' | 'critical';

/** 상태 점: 색으로만 알리는 표시 (뜻은 곁의 글이 말함) */
export function SbStatusDot({ tone }: { tone: SbStatusDotTone }) {
  const styles = useSbStyles(createStyles);
  return <View style={[styles.dot, styles[tone]]} />;
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    dot: { width: sbSize.statusDot, height: sbSize.statusDot, borderRadius: sbRadius.pill },
    urgent: { backgroundColor: colors.urgent },
    feature: { backgroundColor: colors.featureDot },
    critical: { backgroundColor: colors.severityCritical },
  });
