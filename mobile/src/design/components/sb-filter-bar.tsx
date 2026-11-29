import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { ScrollView, StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbRadius, sbSize, sbSpacing } from '../tokens';
import { type SbFilterChipOption, SbFilterChip } from './sb-filter-chips';
import { playSbHaptic } from './sb-haptics';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

/** 거르기 버튼 (막대 맨 앞): 누르면 시트. 고른 조건 수가 있으면 숫자 알약 */
export interface SbFilterBarButton {
  label: string;
  /** 처음 값과 다른 조건 수 (0 이면 숫자 없음) */
  activeCount: number;
  accessibilityLabel: string;
  onPress: () => void;
}

/** 고른 조건 칩 (주 칩 뒤): 이름 + 지움 표시, 누르면 그 조건만 지움 */
export interface SbActiveFilterChip {
  key: string;
  label: string;
  accessibilityLabel: string;
  onRemove: () => void;
}

interface SbFilterBarProps<Value extends string> {
  /** 시트로 고를 조건이 없으면 생략 (버튼 없음) */
  filterButton?: SbFilterBarButton;
  options: SbFilterChipOption<Value>[];
  selectedValue: Value;
  onSelected: (value: Value) => void;
  activeFilters?: SbActiveFilterChip[];
}

// 거르기 버튼·고른 조건 칩 아이콘 크기, 칩 보이는 높이 (누름 상자는 SbPressable 이 44)
const BAR_ICON_SIZE = 16;
const BAR_CHIP_HEIGHT = 36;
const BUTTON_BORDER_WIDTH = 1;

/**
 * 거르기 막대 한 줄 (#138 시안 B): (거르기 버튼 > 시트) + (고른 조건 칩, 누르면 지움) | 주 칩(하나 고름)
 * 고른 조건은 버튼 바로 뒤 (옆으로 넘기지 않아도 보이게)
 * 칩 여러 줄을 한 줄로 줄여 첫 화면에 목록을 더 보여 줌. 넘치면 옆으로 넘겨 봄
 */
export function SbFilterBar<Value extends string>({ filterButton, options, selectedValue, onSelected, activeFilters = [] }: SbFilterBarProps<Value>) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const onOptionPressed = (value: Value) => {
    if (value !== selectedValue) playSbHaptic('selection');
    onSelected(value);
  };
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.bar}>
      {filterButton !== undefined && (
        <SbPressable accessibilityLabel={filterButton.accessibilityLabel} onPress={filterButton.onPress}>
          <View style={styles.filterButton}>
            <MaterialIcons name="tune" size={BAR_ICON_SIZE} color={colors.label} />
            <SbText variant="button" color={colors.label} numberOfLines={sbMaximumLines.singleLine}>
              {filterButton.label}
            </SbText>
            {filterButton.activeCount > 0 && (
              <View style={styles.countPill}>
                <SbText variant="badgeLabel" color={colors.background}>
                  {String(filterButton.activeCount)}
                </SbText>
              </View>
            )}
          </View>
        </SbPressable>
      )}
      {activeFilters.map((activeFilter) => (
        <SbPressable key={activeFilter.key} accessibilityLabel={activeFilter.accessibilityLabel} onPress={activeFilter.onRemove}>
          <View style={styles.activeChip}>
            <SbText variant="button" color={colors.background} numberOfLines={sbMaximumLines.singleLine}>
              {activeFilter.label}
            </SbText>
            <MaterialIcons name="close" size={BAR_ICON_SIZE} color={colors.background} />
          </View>
        </SbPressable>
      ))}
      {(filterButton !== undefined || activeFilters.length > 0) && <View style={styles.divider} />}
      <View style={styles.options} accessibilityRole="tablist">
        {options.map((option) => (
          <SbFilterChip
            key={option.value}
            label={option.label}
            countLabel={option.countLabel}
            isSelected={option.value === selectedValue}
            isQuiet={false}
            onPress={() => onOptionPressed(option.value)}
          />
        ))}
      </View>
    </ScrollView>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    bar: {
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingHorizontal: sbSpacing.pageHorizontal,
      paddingBottom: sbSpacing.extraSmall,
    },
    options: { flexDirection: 'row', gap: sbSpacing.small },
    filterButton: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.extraSmall,
      minHeight: BAR_CHIP_HEIGHT,
      paddingHorizontal: sbSpacing.compact,
      borderRadius: sbRadius.pill,
      borderWidth: BUTTON_BORDER_WIDTH,
      borderColor: colors.separator,
      backgroundColor: colors.surface,
    },
    countPill: {
      minWidth: sbSize.pickIcon + sbSpacing.extraSmall,
      alignItems: 'center',
      paddingHorizontal: sbSpacing.extraSmall,
      borderRadius: sbRadius.pill,
      backgroundColor: colors.label,
    },
    divider: {
      width: StyleSheet.hairlineWidth,
      alignSelf: 'stretch',
      marginVertical: sbSpacing.compact,
      backgroundColor: colors.separator,
    },
    // 고른 조건: 본문색 채움 + 지움 표시 (주 칩 강조색과 구분)
    activeChip: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.extraSmall,
      minHeight: BAR_CHIP_HEIGHT,
      paddingLeft: sbSpacing.compact,
      paddingRight: sbSpacing.small,
      borderRadius: sbRadius.pill,
      backgroundColor: colors.label,
    },
  });
