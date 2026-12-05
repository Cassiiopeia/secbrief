import { StyleSheet, View } from 'react-native';

import { useSbStyles, useSbTheme } from '../theme/use-sb-theme';
import { type SbColors, sbSpacing } from '../tokens';
import { SbPressable } from './sb-pressable';
import { SbText } from './sb-text';

/** 안내 줄 끝 글자 버튼 (예: 원문 보기) */
export interface SbSourceCheckNoteAction {
  label: string;
  onPress: () => void;
}

/**
 * AI 가 쓴 구역 맨 아래 안내 한 줄 (#257): 위 구분선 > 흐린 글 + (글자 버튼 '원문 보기 ›')
 * AI 표시는 아이콘 없이 이 한 줄로만. 놓이는 카드 안쪽 여백은 부모가 정함
 */
export function SbSourceCheckNote({ message, action }: { message: string; action?: SbSourceCheckNoteAction }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  return (
    <View style={styles.note}>
      <View style={styles.message} accessible accessibilityLabel={message}>
        <SbText variant="caption" color={colors.tertiaryLabel}>
          {message}
        </SbText>
      </View>
      {action !== undefined && (
        <SbPressable accessibilityLabel={action.label} accessibilityRole="link" onPress={action.onPress} feedback="dim">
          <View style={styles.action}>
            <SbText variant="button" color={colors.label}>
              {`${action.label} ›`}
            </SbText>
          </View>
        </SbPressable>
      )}
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    note: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingTop: sbSpacing.compact,
      borderTopWidth: StyleSheet.hairlineWidth,
      borderTopColor: colors.separator,
    },
    message: { flex: 1 },
    // 누름 상자 44 는 SbPressable 이 보장, 글자는 세로 가운데
    action: { justifyContent: 'center' },
  });
