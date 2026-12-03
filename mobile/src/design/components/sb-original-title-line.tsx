import { View } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { SbText } from './sb-text';

/** 원문 제목 앞에 붙는 말 (번역 제목 아래 줄: 목록 행·상세 머리 공통, #257) */
export const SB_ORIGINAL_TITLE_PREFIX = '원문 제목 · ';

interface SbOriginalTitleLineProps {
  originalTitle: string;
  /** 읽기 도우미 문구 (예: AI가 번역한 제목이에요. 원문 제목, …) */
  accessibilityLabel: string;
}

/** 상세 머리의 원문 제목 줄: '원문 제목 · 원문' 글만 (아이콘 없음, 줄 수 제한 없음) */
export function SbOriginalTitleLine({ originalTitle, accessibilityLabel }: SbOriginalTitleLineProps) {
  const { colors } = useSbTheme();
  return (
    <View accessible accessibilityLabel={accessibilityLabel}>
      <SbText variant="caption" color={colors.tertiaryLabel}>
        {`${SB_ORIGINAL_TITLE_PREFIX}${originalTitle}`}
      </SbText>
    </View>
  );
}
