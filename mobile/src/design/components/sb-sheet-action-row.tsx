import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbSize, sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbSheetActionRowProps {
  iconName: SbIconName;
  title: string;
  /** 대상 이름 (예: 끌 관심 기술) */
  detail?: string;
  /** 마지막 줄은 구분선 없음 */
  isLast?: boolean;
  onPress: () => void;
}

/** 시트 안 동작 줄 (#308): 아이콘 + 동작 이름 + (대상) + 구분선, 시트의 좌우 여백을 그대로 씀 */
export function SbSheetActionRow({ iconName, title, detail, isLast = false, onPress }: SbSheetActionRowProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <SbPressable accessibilityLabel={detail === undefined ? title : `${title}, ${detail}`} onPress={onPress} feedback="dim">
      <View style={[styles.row, !isLast && styles.separatedRow]}>
        <MaterialIcons name={iconName} size={sbSize.rowIcon} color={colors.label} />
        <View style={styles.texts}>
          <SbText variant="rowTitle" color={colors.label}>
            {title}
          </SbText>
          {detail !== undefined && (
            <SbText variant="caption" color={colors.tertiaryLabel}>
              {detail}
            </SbText>
          )}
        </View>
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    row: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.compact,
      minHeight: sbSize.minimumTouchTarget + sbSpacing.small,
      paddingVertical: sbSpacing.compact,
    },
    separatedRow: { borderBottomWidth: StyleSheet.hairlineWidth, borderBottomColor: colors.separator },
    texts: { flex: 1, gap: sbSpacing.hairline },
  });
