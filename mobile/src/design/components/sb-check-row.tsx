import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbRadius, sbSize, sbSpacing } from '../tokens';
import { playSbHaptic } from './sb-haptics';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbCheckRowProps {
  label: string;
  isChecked: boolean;
  onToggled: (isChecked: boolean) => void;
}

const CHECK_ICON_SIZE = 18;
const CHECK_BORDER_WIDTH = 2;

/** 확인 체크 행: 체크 칸 + 한 줄. 행 전체가 누름 대상 */
export function SbCheckRow({ label, isChecked, onToggled }: SbCheckRowProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <SbPressable
      accessibilityLabel={label}
      accessibilityRole="checkbox"
      accessibilityState={{ checked: isChecked }}
      onPress={() => {
        playSbHaptic('selection');
        onToggled(!isChecked);
      }}
      feedback="dim">
      <View style={styles.row}>
        <View style={[styles.box, isChecked && styles.checkedBox]}>
          {isChecked && <MaterialIcons name="check" size={CHECK_ICON_SIZE} color={colors.onFeature} />}
        </View>
        <SbText variant="rowTitle" color={colors.label}>
          {label}
        </SbText>
      </View>
    </SbPressable>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    row: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.compact, paddingHorizontal: sbSpacing.pageHorizontal, paddingVertical: sbSpacing.medium },
    box: {
      width: sbSize.checkBox,
      height: sbSize.checkBox,
      borderRadius: sbRadius.checkBox,
      borderWidth: CHECK_BORDER_WIDTH,
      borderColor: colors.tertiaryLabel,
      alignItems: 'center',
      justifyContent: 'center',
    },
    checkedBox: { borderColor: colors.feature, backgroundColor: colors.feature },
  });
