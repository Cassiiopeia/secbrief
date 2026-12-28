import { StyleSheet, View } from 'react-native';

import { useSbFontScale } from '../theme/use-sb-font-scale';
import { useSbLargeTextMaximumLines } from '../theme/use-sb-large-text-maximum-lines';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbSize, sbSpacing, toSbPanelStyle } from '../tokens';
import { SbCountUpText } from './sb-count-up-text';
import { SbPressable } from './sb-pressable';
import { SbStatusDot } from './sb-status-dot';
import { SbText } from './sb-text';

/** 건수 타일 색조 3종: feature 보라 점(강조, 예: 악용 중 1건 이상), neutral 점 없음, muted 흐림(0건 "없음") */
export type SbCountTileTone = 'feature' | 'neutral' | 'muted';

interface SbCountTileProps {
  /** 큰 값 (예: +11, 없음) */
  valueLabel: string;
  /** 큰 값이 건수면 그 수와 앞 글자 (값이 바뀔 때만 이전 수 > 새 수로 셈, #140). 없으면 valueLabel 그대로 */
  countUp?: { count: number; prefix: string };
  title: string;
  /** 대표 이름 한 줄 (없으면 생략) */
  detail?: string;
  tone: SbCountTileTone;
  accessibilityLabel: string;
  onPress?: () => void;
}

/** 건수 타일 (#93 오늘 새 소식 띠): 큰 값 > 이름 > (대표 이름 한 줄). 가로 띠 안에 같은 너비로 놓임 */
export function SbCountTile({ valueLabel, countUp, title, detail, tone, accessibilityLabel, onPress }: SbCountTileProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const titleMaximumLines = useSbLargeTextMaximumLines('rowTitle');
  const detailMaximumLines = useSbLargeTextMaximumLines('caption');
  const titleFontScale = useSbFontScale('rowTitle');
  // 칸 폭도 글자 배율만큼: 띄어 쓰지 않은 분야 이름의 낱말 중간 끊김 방지 (#469)
  const tileWidthStyle = { width: sbSize.countTileWidth * Math.max(1, titleFontScale) };
  const foregroundColor = tone === 'muted' ? colors.tertiaryLabel : colors.label;
  return (
    <SbPressable accessibilityLabel={accessibilityLabel} onPress={onPress} isFilling>
      <View style={[styles.tile, tileWidthStyle]}>
        {countUp === undefined ? (
          <SbText variant="statValue" color={foregroundColor} numberOfLines={sbMaximumLines.singleLine}>
            {valueLabel}
          </SbText>
        ) : (
          <SbCountUpText
            targetValue={countUp.count}
            prefix={countUp.prefix}
            unit=""
            variant="statValue"
            color={foregroundColor}
            numberOfLines={sbMaximumLines.singleLine}
          />
        )}
        <View style={styles.titleLine}>
          {tone === 'feature' && <SbStatusDot tone="feature" />}
          <View style={styles.title}>
            <SbText variant="rowTitle" color={foregroundColor} numberOfLines={titleMaximumLines}>
              {title}
            </SbText>
          </View>
        </View>
        {detail !== undefined && (
          <SbText variant="caption" color={colors.tertiaryLabel} numberOfLines={detailMaximumLines}>
            {detail}
          </SbText>
        )}
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    tile: {
      ...toSbPanelStyle(colors),
      // 큰 글씨에서 줄 수가 달라도 띠 안 칸 높이는 같게
      flexGrow: 1,
      minHeight: sbSize.countTileMinimumHeight,
      padding: sbSpacing.statTilePadding,
      gap: sbSpacing.hairline,
    },
    titleLine: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.extraSmall },
    title: { flexShrink: 1 },
  });
