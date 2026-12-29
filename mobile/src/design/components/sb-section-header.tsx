import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { useSbFontScale } from '../theme/use-sb-font-scale';
import { useSbTheme } from '../theme/use-sb-theme';
import { sbSize, sbSpacing } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

/** 구역 제목 오른쪽 이동 버튼 (예: 전체 보기) */
export interface SbSectionAction {
  label: string;
  accessibilityLabel: string;
  onPress: () => void;
}

interface SbSectionHeaderProps {
  title: string;
  /** 제목 아래 한 줄 설명 */
  caption?: string;
  action?: SbSectionAction;
  /** 제목 오른쪽 조작 부품 (예: 관심 있어요 알약) */
  accessory?: ReactNode;
}

const ACTION_ICON_SIZE = 18;
// 이 배율 이상 큰 글자면 조작 부품을 제목 아래로 내림 (좁은 화면에서 제목의 CVE 번호가 끊김, #469)
const STACKED_ACCESSORY_FONT_SCALE = 1.3;

/** 구역 제목: 모든 탭에서 같은 크기·여백 (제목 + (설명) + 오른쪽 이동 버튼) */
export function SbSectionHeader({ title, caption, action, accessory }: SbSectionHeaderProps) {
  const { colors } = useSbTheme();
  const isLargeText = useSbFontScale('button') >= STACKED_ACCESSORY_FONT_SCALE;
  const isAccessoryStacked = accessory !== undefined && isLargeText;
  return (
    <View style={[styles.header, isAccessoryStacked && styles.stackedHeader]}>
      <View style={isAccessoryStacked ? styles.stackedText : styles.text}>
        {/* 제목 줄: 이동 버튼은 설명 유무와 관계없이 제목과 세로 가운데 */}
        <View style={styles.titleLine}>
          <View style={styles.title} accessibilityRole="header">
            <SbText variant="sectionLabel" color={colors.tertiaryLabel}>
              {title}
            </SbText>
          </View>
          {action !== undefined && (
            <View style={styles.actionSlot}>
              <SbPressable accessibilityLabel={action.accessibilityLabel} onPress={action.onPress} feedback="dim">
                <View style={styles.action}>
                  <SbText variant="button" color={colors.secondaryLabel}>
                    {action.label}
                  </SbText>
                  <MaterialIcons name="chevron-right" size={ACTION_ICON_SIZE} color={colors.secondaryLabel} />
                </View>
              </SbPressable>
            </View>
          )}
        </View>
        {caption !== undefined && (
          <SbText variant="caption" color={colors.tertiaryLabel}>
            {caption}
          </SbText>
        )}
      </View>
      {accessory}
    </View>
  );
}

const styles = StyleSheet.create({
  header: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    gap: sbSpacing.small,
    paddingHorizontal: sbSpacing.pageHorizontal,
    paddingTop: sbSpacing.large,
    paddingBottom: sbSpacing.small,
  },
  text: { flex: 1, gap: sbSpacing.hairline },
  stackedHeader: { flexDirection: 'column', alignItems: 'flex-start' },
  stackedText: { alignSelf: 'stretch', gap: sbSpacing.hairline },
  // 넘친 누름 상자가 아래 설명 글보다 먼저 눌리게 위에 둠
  titleLine: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small, zIndex: 1 },
  title: { flex: 1, flexDirection: 'row', alignItems: 'center', gap: sbSpacing.extraSmall },
  // 누름 상자(44)가 제목 줄 높이를 늘리지 않게 음수 여백은 상자 바깥에서 상쇄
  actionSlot: { marginVertical: -sbSpacing.compact, marginRight: -sbSpacing.extraSmall },
  action: { flexDirection: 'row', alignItems: 'center', minHeight: sbSize.minimumTouchTarget },
});
