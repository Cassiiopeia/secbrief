import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { sbSize, sbSpacing } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

interface SbCountIconButtonProps {
  /** 누르기 전·누른 뒤 아이콘 (예: thumb-up-off-alt / thumb-up-alt) */
  iconName: SbIconName;
  activeIconName: SbIconName;
  isActive: boolean;
  /** 아이콘 옆 숫자 (없으면 아이콘만: 숫자를 주지 않는 이전 서버) */
  count?: number;
  accessibilityLabel: string;
  onPress: () => void;
}

const ICON_SIZE = 24;

/** 아이콘 + 고정폭 숫자 버튼 (#127 상세 좋아요): 누르면 채운 아이콘·숫자가 그 자리에서 바뀜, 터치 영역은 최소 터치 크기 */
export function SbCountIconButton({ iconName, activeIconName, isActive, count, accessibilityLabel, onPress }: SbCountIconButtonProps) {
  const { colors } = useSbTheme();
  return (
    <SbPressable accessibilityLabel={accessibilityLabel} accessibilityState={{ selected: isActive }} onPress={onPress} feedback="dim">
      <View style={styles.button}>
        <MaterialIcons name={isActive ? activeIconName : iconName} size={ICON_SIZE} color={colors.label} />
        {count !== undefined && (
          <SbText variant="countLabel" color={colors.label}>
            {String(count)}
          </SbText>
        )}
      </View>
    </SbPressable>
  );
}

const styles = StyleSheet.create({
  button: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: sbSpacing.extraSmall,
    minWidth: sbSize.minimumTouchTarget,
    height: sbSize.minimumTouchTarget,
    paddingHorizontal: sbSpacing.extraSmall,
  },
});
