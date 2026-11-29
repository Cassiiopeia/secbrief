import { useEffect } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import Animated, { interpolateColor, useAnimatedStyle, useSharedValue, withTiming } from 'react-native-reanimated';

import { useSbTheme } from '../theme/use-sb-theme';
import { sbMotion, sbRadius, sbSpacing } from '../tokens';
import { playSbHaptic } from './sb-haptics';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

export interface SbFilterChipOption<Value extends string> {
  value: Value;
  label: string;
  /** 이름 뒤 작은 글자 (예: 오늘 새 소식 +3, 고른 수 6). 없으면 이름만 */
  countLabel?: string;
}

interface SbFilterChipsProps<Value extends string> {
  options: SbFilterChipOption<Value>[];
  selectedValue: Value;
  onSelected: (value: Value) => void;
  /** accent 첫째 줄 칩(선택 = 강조색), quiet 둘째 줄 칩(선택 = 본문색 채움: 첫째 줄보다 덜 튀게) */
  tone?: 'accent' | 'quiet';
  /** scroll 한 줄 옆으로 넘김(기본), wrap 줄바꿈 격자 (시트 안, #138) */
  layout?: 'scroll' | 'wrap';
  /** 칩 길게 누름 (숨은 지름길, #128). 값마다 받을지는 isLongPressable 로 */
  longPress?: { isLongPressable: (value: Value) => boolean; accessibilityLabel: string; onLongPressed: (value: Value) => void };
}

// 칩 보이는 높이 (누름 상자는 SbPressable 이 44 로 넓힘, #141)
const FILTER_CHIP_HEIGHT = 36;

/** 필터 칩 묶음: 한 줄(넘치면 옆으로 넘겨 봄) 또는 줄바꿈 격자(시트 안). 선택 칩은 강조색 바탕 + 강조색 위 글자 */
export function SbFilterChips<Value extends string>({ options, selectedValue, onSelected, tone = 'accent', layout = 'scroll', longPress }: SbFilterChipsProps<Value>) {
  const onChipPressed = (value: Value) => {
    if (value !== selectedValue) playSbHaptic('selection');
    onSelected(value);
  };
  const chips = options.map((option) => (
    <SbFilterChip
      key={option.value}
      label={option.label}
      countLabel={option.countLabel}
      isSelected={option.value === selectedValue}
      isQuiet={tone === 'quiet'}
      onPress={() => onChipPressed(option.value)}
      onLongPress={longPress?.isLongPressable(option.value) ? () => longPress.onLongPressed(option.value) : undefined}
      longPressAccessibilityLabel={longPress?.accessibilityLabel}
    />
  ));
  if (layout === 'wrap') {
    return (
      <View style={styles.wrapChips} accessibilityRole="tablist">
        {chips}
      </View>
    );
  }
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.chips} accessibilityRole="tablist">
      {chips}
    </ScrollView>
  );
}

export interface SbFilterChipProps {
  label: string;
  countLabel?: string;
  isSelected: boolean;
  isQuiet: boolean;
  onPress: () => void;
  onLongPress?: () => void;
  longPressAccessibilityLabel?: string;
}

/** 칩 하나: 선택 여부가 바뀌면 바탕색이 부드럽게 바뀜 (거르기 막대도 같은 칩) */
export function SbFilterChip({ label, countLabel, isSelected, isQuiet, onPress, onLongPress, longPressAccessibilityLabel }: SbFilterChipProps) {
  const { colors } = useSbTheme();
  const restingColor = isQuiet ? colors.surface : colors.surfaceRaised;
  const selectedColor = isQuiet ? colors.label : colors.accent;
  const selectedLabelColor = isQuiet ? colors.background : colors.onAccent;
  // 선택 진행도 (0 안 고름 ~ 1 고름)
  const selectionProgress = useSharedValue(isSelected ? 1 : 0);
  useEffect(() => {
    selectionProgress.set(
      withTiming(isSelected ? 1 : 0, { duration: sbMotion.tabSwitchMilliseconds, easing: sbMotion.tabSwitchEasing }),
    );
  }, [isSelected, selectionProgress]);
  const animatedStyle = useAnimatedStyle(() => ({
    backgroundColor: interpolateColor(selectionProgress.value, [0, 1], [restingColor, selectedColor]),
  }));
  return (
    <SbPressable
      accessibilityLabel={countLabel === undefined ? label : `${label} ${countLabel}`}
      accessibilityRole="tab"
      accessibilityState={{ selected: isSelected }}
      onPress={onPress}
      onLongPress={onLongPress}
      longPressAccessibilityLabel={longPressAccessibilityLabel}>
      <Animated.View style={[styles.chip, animatedStyle]}>
        <SbText variant="button" color={isSelected ? selectedLabelColor : colors.secondaryLabel}>
          {label}
        </SbText>
        {countLabel !== undefined && (
          <SbText variant="timeLabel" color={isSelected ? selectedLabelColor : colors.urgent}>
            {countLabel}
          </SbText>
        )}
      </Animated.View>
    </SbPressable>
  );
}

const styles = StyleSheet.create({
  // 시트 안 격자: 줄 사이는 누름 상자(44)가 띄워 줌
  wrapChips: { flexDirection: 'row', flexWrap: 'wrap', columnGap: sbSpacing.small },
  // 위아래 여백은 누름 상자(44)가 품음 (보이는 칩 36)
  chips: {
    gap: sbSpacing.small,
    paddingHorizontal: sbSpacing.pageHorizontal,
    paddingBottom: sbSpacing.extraSmall,
  },
  chip: {
    minHeight: FILTER_CHIP_HEIGHT,
    flexDirection: 'row',
    alignItems: 'center',
    gap: sbSpacing.extraSmall,
    justifyContent: 'center',
    paddingHorizontal: sbSpacing.medium,
    borderRadius: sbRadius.pill,
  },
});
