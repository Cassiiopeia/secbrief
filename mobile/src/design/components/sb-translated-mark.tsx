import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { View, useWindowDimensions } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { sbMaximumFontScale, sbTypography } from '../tokens';

// 번역 표시 아이콘 크기: 메타 줄 글자(timeLabel)보다 조금 크게 (글자 확대 한도까지 함께 커짐)
const TRANSLATED_MARK_SIZE_RATIO = 1.25;

interface SbTranslatedMarkProps {
  /** 읽기 도우미 문구 (예: AI가 번역한 제목이에요) */
  accessibilityLabel: string;
  /** 아이콘 색 (기본: 옅은 글자색) */
  color?: string;
}

/** AI 번역 표시: 번역 아이콘 하나 (글자 없음). 카드·행·상세에 한 번만 */
export function SbTranslatedMark({ accessibilityLabel, color }: SbTranslatedMarkProps) {
  const { colors } = useSbTheme();
  const { fontScale } = useWindowDimensions();
  const iconSize = Math.round(sbTypography.timeLabel.fontSize * TRANSLATED_MARK_SIZE_RATIO * Math.min(fontScale, sbMaximumFontScale.compact));
  return (
    <View accessible accessibilityRole="image" accessibilityLabel={accessibilityLabel}>
      <MaterialIcons name="translate" size={iconSize} color={color ?? colors.tertiaryLabel} />
    </View>
  );
}
