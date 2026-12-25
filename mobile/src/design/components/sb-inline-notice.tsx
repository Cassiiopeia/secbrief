import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';
import Animated from 'react-native-reanimated';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbLineWidth, sbSize, sbSpacing, toSbPanelStyle } from '../tokens';
import { sbRevealEnteringOnNative } from './sb-layout-motion';
import { useIsInSbRowGroup } from './sb-row-frame';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

const NOTICE_ICON_SIZE = 16;

/** 안내 줄 끝 글자 버튼 (예: 모든 출처 보기, #139) */
export interface SbInlineNoticeAction {
  label: string;
  onPress: () => void;
}

/** 구역 안 안내 한 줄: 정보 아이콘 + 문구 + (글자 버튼). 선 판 상자 (줄 묶음 판 안에서는 줄처럼), 붙을 때 살짝 내려오며 나타남 */
export function SbInlineNotice({ message, action }: { message: string; action?: SbInlineNoticeAction }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isInRowGroup = useIsInSbRowGroup();
  return (
    <Animated.View style={!isInRowGroup && styles.wrap} entering={sbRevealEnteringOnNative}>
      {/* 버튼이 있으면 묶지 않음 (읽기 도우미가 버튼을 따로 누를 수 있게) */}
      <View style={[styles.notice, isInRowGroup ? styles.groupedNotice : styles.boxedNotice]} accessible={action === undefined} accessibilityLabel={action === undefined ? message : undefined}>
        <MaterialIcons name="info-outline" size={NOTICE_ICON_SIZE} color={colors.tertiaryLabel} />
        <View style={styles.text}>
          <SbText variant="caption" color={colors.secondaryLabel}>
            {message}
          </SbText>
        </View>
        {action !== undefined && (
          <SbPressable accessibilityLabel={action.label} onPress={action.onPress} feedback="dim">
            <View style={styles.action}>
              <SbText variant="button" color={colors.label}>
                {action.label}
              </SbText>
            </View>
          </SbPressable>
        )}
      </View>
    </Animated.View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    wrap: { paddingHorizontal: sbSpacing.tileHorizontal, paddingVertical: sbSpacing.small },
    notice: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingHorizontal: sbSpacing.compact,
      paddingVertical: sbSpacing.compact,
    },
    boxedNotice: toSbPanelStyle(colors),
    // 줄 묶음 판 안: 상자 없이 줄처럼 (아래 선은 줄과 같음)
    groupedNotice: { paddingHorizontal: sbSpacing.pageHorizontal, borderBottomWidth: sbLineWidth, borderBottomColor: colors.separator },
    text: { flex: 1 },
    action: { minHeight: sbSize.minimumTouchTarget, justifyContent: 'center' },
  });
