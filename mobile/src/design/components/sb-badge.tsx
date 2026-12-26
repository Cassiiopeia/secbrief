import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, type SbSeverityTone, sbLineWidth, sbMaximumLines, sbRadius, sbSpacing, toSbSeverityColor } from '../tokens';
import { SbStatusDot, type SbStatusDotTone } from './sb-status-dot';
import { SbText } from './sb-text';

/**
 * 배지 색조 5종: neutral 분류, notice 새로 등장, urgent 긴급, exploited 악용 중, subject 회사·제품 (모두 테두리 꼬리표, 점 색은 toBadgeDotTone)
 * + 심각도 4단계: critical, high, medium, low (심각도 색 테두리와 글자)
 */
export type SbBadgeTone = 'neutral' | 'notice' | 'urgent' | 'exploited' | 'subject' | SbSeverityTone;

export interface SbBadgeContent {
  label: string;
  tone: SbBadgeTone;
}

/** 배지 한 개 (테두리 꼬리표, 상태 배지는 앞에 색 점) */
export function SbBadge({ label, tone }: SbBadgeContent) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const dotTone = toBadgeDotTone(tone);
  const severityColor = isSeverityTone(tone) ? toSbSeverityColor(colors, tone) : undefined;
  return (
    <View style={[styles.badge, isSeverityTone(tone) && styles[tone]]}>
      {dotTone !== undefined && <SbStatusDot tone={dotTone} />}
      <View style={styles.label}>
        <SbText variant="badgeLabel" color={severityColor ?? colors.secondaryLabel} numberOfLines={sbMaximumLines.singleLine}>
          {label}
        </SbText>
      </View>
    </View>
  );
}

/** 배지 줄: 좁으면 다음 줄로 넘김. 배지가 없으면 아무것도 그리지 않음 */
export function SbBadgeRow({ badges }: { badges: SbBadgeContent[] }) {
  if (badges.length === 0) return null;
  return (
    <View style={rowStyles.row}>
      {badges.map((badge) => (
        <SbBadge key={`${badge.tone}-${badge.label}`} label={badge.label} tone={badge.tone} />
      ))}
    </View>
  );
}

/** 상태 배지의 점 색: notice 새로 등장(민트·보라), urgent 긴급(보라), exploited 악용 중(빨강). 분류·제품은 점 없음 */
function toBadgeDotTone(tone: SbBadgeTone): SbStatusDotTone | undefined {
  switch (tone) {
    case 'notice':
      return 'urgent';
    case 'urgent':
      return 'feature';
    case 'exploited':
      return 'critical';
    default:
      return undefined;
  }
}

function isSeverityTone(tone: SbBadgeTone): tone is SbSeverityTone {
  return tone === 'critical' || tone === 'high' || tone === 'medium' || tone === 'low';
}

const rowStyles = StyleSheet.create({
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: sbSpacing.extraSmall },
});

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    badge: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.extraSmall,
      maxWidth: '100%',
      paddingHorizontal: sbSpacing.small,
      paddingVertical: sbSpacing.hairline,
      borderRadius: sbRadius.tag,
      borderWidth: sbLineWidth,
      borderColor: colors.outline,
    },
    label: { flexShrink: 1 },
    critical: { borderColor: colors.severityCritical },
    high: { borderColor: colors.severityHigh },
    medium: { borderColor: colors.severityMedium },
    low: { borderColor: colors.severityLow },
  });
