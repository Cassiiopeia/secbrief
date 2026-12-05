import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbMaximumLines, sbRadius, sbSize, sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { playSbHaptic } from './sb-haptics';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbSubscribePillProps {
  /** 켜짐·꺼짐 글자 (예: 알림 받기 / 알림 받는 중). 디자인 계층은 문구를 갖지 않음 */
  label: string;
  isOn: boolean;
  /** 읽기 도우미 문구 (무엇의 알림인지 포함) */
  accessibilityLabel: string;
  onPress: () => void;
  /** 꺼짐·켜짐 아이콘 (기본: 알림 종) */
  iconName?: SbIconName;
  activeIconName?: SbIconName;
}

const ICON_SIZE = 16;

/**
 * 알림 받기 알약 (#128): 종 아이콘 + 글자. 꺼짐은 회색 바탕, 켜짐은 본문색 채움(켠 상태가 그대로 보이게)
 * 분야·생태계·제품 화면 머리, 기사 상세 영향 대상, 취약점 탭 분야 줄이 함께 씀
 */
export function SbSubscribePill({
  label,
  isOn,
  accessibilityLabel,
  onPress,
  iconName = 'notifications-none',
  activeIconName = 'notifications-active',
}: SbSubscribePillProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const foregroundColor = isOn ? colors.background : colors.label;
  const onPillPressed = () => {
    playSbHaptic('light');
    onPress();
  };
  return (
    <SbPressable
      accessibilityLabel={accessibilityLabel}
      accessibilityRole="switch"
      accessibilityState={{ checked: isOn }}
      onPress={onPillPressed}>
      <View style={[styles.pill, isOn && styles.onPill]}>
        <MaterialIcons name={isOn ? activeIconName : iconName} size={ICON_SIZE} color={foregroundColor} />
        <SbText variant="button" color={foregroundColor} numberOfLines={sbMaximumLines.singleLine}>
          {label}
        </SbText>
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    pill: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.extraSmall,
      minHeight: sbSize.pickHeight,
      paddingHorizontal: sbSpacing.compact,
      borderRadius: sbRadius.pill,
      backgroundColor: colors.surfaceRaised,
    },
    onPill: { backgroundColor: colors.label },
  });
