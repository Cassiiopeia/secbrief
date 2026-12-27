import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbLargeTextMaximumLines } from '../theme/use-sb-large-text-maximum-lines';
import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbOpacity, sbRadius, sbSize, sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbFilledButtonProps {
  label: string;
  /** 글자 뒤 아이콘 (예: open-in-new) */
  trailingIconName?: SbIconName;
  /** 읽기 도우미 문구 (없으면 label) */
  accessibilityLabel?: string;
  /** accent 주 버튼(민트 바탕), quiet 곁들이는 버튼(회색 바탕: 주 버튼과 겨루지 않게), destructive 지우는 동작(위험 색 바탕, #127) */
  tone?: 'accent' | 'quiet' | 'destructive';
  /** 아직 누를 수 없음 (흐리게, 누름 없음) */
  isDisabled?: boolean;
  onPress: () => void;
}

const ICON_SIZE = 18;

/** 채움 버튼 3종 (민트 바탕 주 버튼, 회색 바탕 곁들이는 버튼, 위험 색 지우는 버튼). 부모가 넓이를 주면 그만큼 채움 */
export function SbFilledButton({ label, trailingIconName, accessibilityLabel, tone = 'accent', isDisabled = false, onPress }: SbFilledButtonProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isQuiet = tone === 'quiet';
  const isDestructive = tone === 'destructive';
  const foregroundColor = toForegroundColor(colors, tone);
  // 큰 글자에서는 두 줄: 좁은 버튼에서 하는 일이 잘리지 않게
  const labelMaximumLines = useSbLargeTextMaximumLines('button');
  return (
    <SbPressable
      accessibilityLabel={accessibilityLabel ?? label}
      accessibilityState={{ disabled: isDisabled }}
      onPress={isDisabled ? undefined : onPress}>
      <View style={[styles.button, isQuiet && styles.quietButton, isDestructive && styles.destructiveButton, isDisabled && styles.disabledButton]}>
        <View style={styles.label}>
          <SbText variant="button" color={foregroundColor} numberOfLines={labelMaximumLines} isCentered>
            {label}
          </SbText>
        </View>
        {trailingIconName !== undefined && <MaterialIcons name={trailingIconName} size={ICON_SIZE} color={foregroundColor} />}
      </View>
    </SbPressable>
  );
}

/** 버튼 종류 > 글자·아이콘 색 */
function toForegroundColor(colors: SbColors, tone: SbFilledButtonProps['tone']): string {
  if (tone === 'quiet') return colors.label;
  return tone === 'destructive' ? colors.onDestructive : colors.onAccent;
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    label: { flexShrink: 1 },
    button: {
      flexDirection: 'row',
      alignItems: 'center',
      justifyContent: 'center',
      gap: sbSpacing.small,
      minHeight: sbSize.minimumTouchTarget,
      paddingHorizontal: sbSpacing.large,
      paddingVertical: sbSpacing.compact,
      borderRadius: sbRadius.button,
      backgroundColor: colors.accent,
    },
    quietButton: { backgroundColor: colors.surfaceRaised },
    destructiveButton: { backgroundColor: colors.severityCritical },
    disabledButton: { opacity: sbOpacity.disabled },
  });
