import { StyleSheet, View } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { sbMaximumLines, sbSpacing } from '../tokens';
import { SbBadge, type SbBadgeContent } from './sb-badge';
import { SbText } from './sb-text';
import { SbTranslatedMark } from './sb-translated-mark';

/** 소식 머리 줄 내용 (#137): 상태 배지 0~1개 + 분류 · 출처 · 시간 한 줄 */
export interface SbArticleKickerContent {
  /** 상태 배지 (악용 중 > 긴급 > 널리 씀 중 1개, 없으면 글만) */
  statusBadge?: SbBadgeContent;
  /** 분류 · 출처 · 시간 */
  label: string;
}

interface SbArticleKickerProps {
  kicker: SbArticleKickerContent;
  /** 번역 표시 읽기 도우미 문구 (있으면 줄 끝에 번역 아이콘) */
  translatedMarkLabel?: string;
}

/**
 * 소식 머리 줄 (카드·행·큰 카드 공통, 제목 위): (상태 배지) + 분류 · 출처 · 시간 + (번역 아이콘)
 * 늘 한 줄: 긴 글은 줄이고 배지·아이콘은 남김
 */
export function SbArticleKicker({ kicker, translatedMarkLabel }: SbArticleKickerProps) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.line}>
      {kicker.statusBadge !== undefined && <SbBadge label={kicker.statusBadge.label} tone={kicker.statusBadge.tone} />}
      <View style={styles.label}>
        <SbText variant="kicker" color={colors.tertiaryLabel} numberOfLines={sbMaximumLines.singleLine}>
          {kicker.label}
        </SbText>
      </View>
      {translatedMarkLabel !== undefined && <SbTranslatedMark accessibilityLabel={translatedMarkLabel} />}
    </View>
  );
}

const styles = StyleSheet.create({
  line: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
  label: { flexShrink: 1 },
});
