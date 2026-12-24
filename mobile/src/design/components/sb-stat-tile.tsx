import { Children, type ReactNode, createContext, useContext } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbFontScale } from '../theme/use-sb-font-scale';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbMaximumFontScale, sbSpacing, sbTypography, toSbPanelStyle } from '../tokens';
import { SbCapsLabel } from './sb-caps-label';
import { SbCountUpText } from './sb-count-up-text';
import { SbPressable } from './sb-pressable';
import { SbStatusDot } from './sb-status-dot';
import { SbText } from './sb-text';

/** 통계 칸 색조 2종: feature 보라 점(가장 강조할 통계 하나), neutral 점 없음 */
export type SbStatTileTone = 'feature' | 'neutral';

interface SbStatTileProps {
  label: string;
  /** 큰 값: 글자(예: 랜섬웨어) 또는 0 에서 세어 올라가는 숫자(예: 12 + 일) */
  value: { text: string } | { countTarget: number; countUnit: string };
  detail: string;
  tone: SbStatTileTone;
  onPress?: () => void;
}

const MINIMUM_HEIGHT = 96;
// 좁은 줄: 칸이 이 수 이상이면 큰 글자에서 라벨이 두 줄이 될 수 있음
const NARROW_ROW_TILE_COUNT = 3;

/** 라벨 두 줄 자리를 비워 둘지 (좁은 줄 + 큰 글자: 큰 값 높이를 맞춤) */
const SbStatLabelReserveContext = createContext(false);

/** 통계 칸: 라벨 + 큰 값 (상태 점) + 한 줄 설명. 판은 SbStatGroup 이 그림. onPress 를 주면 누를 수 있음 */
export function SbStatTile({ label, value, detail, tone, onPress }: SbStatTileProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isLabelReserved = useContext(SbStatLabelReserveContext);
  // 읽기 도우미용 값 (세어 올리는 숫자는 목표값으로)
  const valueText = 'text' in value ? value.text : `${value.countTarget}${value.countUnit}`;
  return (
    <SbPressable accessibilityLabel={`${label}, ${valueText}, ${detail}`} onPress={onPress} feedback="dim" isFilling>
      <View style={styles.tile}>
        <View style={isLabelReserved && styles.reservedLabel}>
          <SbCapsLabel text={label} color={colors.tertiaryLabel} />
        </View>
        {/* 점은 큰 값 뒤: 라벨 줄에 두면 좁은 3칸에서 라벨이 밀려 큰 값 높이가 어긋남 */}
        <View style={styles.value}>
          <View style={styles.valueText}>
            {'text' in value ? (
              <SbText variant="statValue" color={colors.label}>
                {value.text}
              </SbText>
            ) : (
              <SbCountUpText targetValue={value.countTarget} unit={value.countUnit} variant="statValue" color={colors.label} />
            )}
          </View>
          {tone === 'feature' && <SbStatusDot tone="feature" />}
        </View>
        <SbText variant="caption" color={colors.tertiaryLabel}>
          {detail}
        </SbText>
      </View>
    </SbPressable>
  );
}

/** 통계 판: 1px 선 판 하나에 줄(SbStatRow)을 쌓고 줄 사이를 선으로 나눔 */
export function SbStatGroup({ children }: { children: ReactNode }) {
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.group}>
      {Children.toArray(children).map((child, childIndex) => (
        <View key={childIndex} style={childIndex > 0 && styles.nextRow}>
          {child}
        </View>
      ))}
    </View>
  );
}

/** 통계 판의 한 줄: 칸을 같은 너비로 나란히, 칸 사이 세로선 */
export function SbStatRow({ children }: { children: ReactNode }) {
  const styles = useSbStyles(createStyles);
  const labelFontScale = useSbFontScale('capsLabel');
  const tiles = Children.toArray(children);
  return (
    <SbStatLabelReserveContext.Provider value={tiles.length >= NARROW_ROW_TILE_COUNT && labelFontScale > 1}>
      <View style={styles.row}>
        {tiles.map((child, childIndex) => (
          <View key={childIndex} style={[styles.cell, childIndex > 0 && styles.nextCell]}>
            {child}
          </View>
        ))}
      </View>
    </SbStatLabelReserveContext.Provider>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    group: { ...toSbPanelStyle(colors), overflow: 'hidden' },
    nextRow: { borderTopWidth: sbLineWidth, borderTopColor: colors.separator },
    row: { flexDirection: 'row' },
    cell: { flex: 1 },
    nextCell: { borderLeftWidth: sbLineWidth, borderLeftColor: colors.separator },
    tile: { flex: 1, minHeight: MINIMUM_HEIGHT, padding: sbSpacing.statTilePadding },
    value: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small, marginTop: sbSpacing.small, marginBottom: sbSpacing.extraSmall },
    valueText: { flexShrink: 1 },
    reservedLabel: { minHeight: sbTypography.capsLabel.lineHeight * sbMaximumFontScale.compact * 2 },
  });
