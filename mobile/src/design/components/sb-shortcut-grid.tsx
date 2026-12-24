import { StyleSheet, useWindowDimensions, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbSize, sbSpacing, toSbEffectiveFontScale, toSbPanelStyle } from '../tokens';
import { SbCoverArt, type SbCoverKind, toSbNeutralCoverPalette } from './sb-cover-art';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

export interface SbShortcut {
  /** 고유 값 (누름 때 그대로 돌려줌) */
  key: string;
  label: string;
  coverKind: SbCoverKind;
  accessibilityLabel: string;
}

interface SbShortcutGridProps {
  shortcuts: SbShortcut[];
  onShortcutPress: (key: string) => void;
}

// 글자 1.0배에서 여섯 글자 이름이 한 줄에 들어가는 칸 폭, 한 줄 칸 수 범위
const MINIMUM_CELL_WIDTH = 80;
const MINIMUM_COLUMNS = 2;
const MAXIMUM_COLUMNS = 4;

/** 바로가기 격자 (한 줄 4칸, 큰 글자·좁은 폭이면 3칸·2칸): 작은 커버 그림 + 이름. 누르면 그 묶음의 목록으로 */
export function SbShortcutGrid({ shortcuts, onShortcutPress }: SbShortcutGridProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  // 칸 수 줄이기: 이름이 낱말 가운데서 끊기지 않게 (#404)
  const { width, fontScale } = useWindowDimensions();
  const fittingColumns = Math.floor(width / (MINIMUM_CELL_WIDTH * toSbEffectiveFontScale(fontScale, 'caption')));
  const columns = Math.min(MAXIMUM_COLUMNS, Math.max(MINIMUM_COLUMNS, fittingColumns));
  const columnStyle = columns === MAXIMUM_COLUMNS ? styles.quarterCell : columns === MINIMUM_COLUMNS ? styles.halfCell : styles.thirdCell;
  return (
    <View style={styles.grid}>
      {shortcuts.map((shortcut) => (
        <View key={shortcut.key} style={columnStyle}>
          <SbPressable accessibilityLabel={shortcut.accessibilityLabel} onPress={() => onShortcutPress(shortcut.key)}>
            <View style={styles.shortcut}>
              <View style={styles.art}>
                <SbCoverArt kind={shortcut.coverKind} palette={toSbNeutralCoverPalette(colors)} />
              </View>
              <SbText variant="caption" color={colors.label} numberOfLines={sbMaximumLines.singleLine} isCentered>
                {shortcut.label}
              </SbText>
            </View>
          </SbPressable>
        </View>
      ))}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    grid: { flexDirection: 'row', flexWrap: 'wrap', paddingHorizontal: sbSpacing.tileHorizontal, rowGap: sbSpacing.compact },
    quarterCell: { width: '25%' },
    thirdCell: { width: '33.33%' },
    halfCell: { width: '50%' },
    shortcut: { alignItems: 'center', gap: sbSpacing.small, paddingHorizontal: sbSpacing.extraSmall },
    art: {
      width: sbSize.shortcutArt,
      height: sbSize.shortcutArt,
      ...toSbPanelStyle(colors),
      overflow: 'hidden',
    },
  });
