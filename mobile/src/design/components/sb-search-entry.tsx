import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbLargeTextMaximumLines } from '../theme/use-sb-large-text-maximum-lines';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize, sbSpacing } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbSearchEntryProps {
  placeholder: string;
  accessibilityLabel: string;
  onPress: () => void;
}

/** 검색 들머리: 검색 입력창처럼 보이는 버튼 (누르면 검색 화면으로) */
export function SbSearchEntry({ placeholder, accessibilityLabel, onPress }: SbSearchEntryProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const maximumLines = useSbLargeTextMaximumLines('rowTitle');
  return (
    <SbPressable accessibilityLabel={accessibilityLabel} accessibilityRole="search" onPress={onPress}>
      <View style={styles.wrap}>
        <View style={styles.entry}>
          <MaterialIcons name="search" size={sbSize.rowIcon} color={colors.tertiaryLabel} />
          <View style={styles.placeholder}>
            <SbText variant="rowTitle" color={colors.tertiaryLabel} numberOfLines={maximumLines}>
              {placeholder}
            </SbText>
          </View>
        </View>
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    placeholder: { flexShrink: 1 },
    wrap: { paddingHorizontal: sbSpacing.pageHorizontal, paddingBottom: sbSpacing.small },
    entry: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      minHeight: sbSize.minimumTouchTarget,
      // 두 줄일 때 글자가 둥근 칸 끝에 닿지 않게 (한 줄은 최소 높이 안이라 그대로)
      paddingVertical: sbSpacing.extraSmall,
      paddingHorizontal: sbSpacing.compact,
      borderRadius: sbRadius.pill,
      backgroundColor: colors.surfaceRaised,
    },
  });
