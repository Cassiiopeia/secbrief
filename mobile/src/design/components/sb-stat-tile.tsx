import { Children, type ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbSize, sbSpacing, toSbPanelStyle } from '../tokens';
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

/** 통계 칸: (상태 점) 라벨 + 큰 값 + 한 줄 설명. 판은 SbStatGroup 이 그림. onPress 를 주면 누를 수 있음 */
export function SbStatTile({ label, value, detail, tone, onPress }: SbStatTileProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  // 읽기 도우미용 값 (세어 올리는 숫자는 목표값으로)
  const valueText = 'text' in value ? value.text : `${value.countTarget}${value.countUnit}`;
  return (
    <SbPressable accessibilityLabel={`${label}, ${valueText}, ${detail}`} onPress={onPress} feedback="dim" isFilling>
      <View style={styles.tile}>
        <View style={styles.labelLine}>
          {tone === 'feature' && (
            <View style={styles.dot}>
              <SbStatusDot tone="feature" />
            </View>
          )}
          <SbCapsLabel text={label} color={colors.tertiaryLabel} />
        </View>
        <View style={styles.value}>
          {'text' in value ? (
            <SbText variant="statValue" color={colors.label}>
              {value.text}
            </SbText>
          ) : (
            <SbCountUpText targetValue={value.countTarget} unit={value.countUnit} variant="statValue" color={colors.label} />
          )}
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
  return (
    <View style={styles.row}>
      {Children.toArray(children).map((child, childIndex) => (
        <View key={childIndex} style={[styles.cell, childIndex > 0 && styles.nextCell]}>
          {child}
        </View>
      ))}
    </View>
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
    // 점은 칸 왼쪽 여백에 둠 (좁은 3칸에서 라벨이 밀려 줄이 바뀌면 큰 값의 높이가 어긋남)
    labelLine: { justifyContent: 'center' },
    dot: { position: 'absolute', left: -(sbSize.statusDot + sbSpacing.hairline) },
    value: { marginTop: sbSpacing.small, marginBottom: sbSpacing.extraSmall },
  });
