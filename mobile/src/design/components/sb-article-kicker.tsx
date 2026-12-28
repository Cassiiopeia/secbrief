import { StyleSheet, View } from 'react-native';

import { useSbFontScale } from '../theme/use-sb-font-scale';
import { useSbTheme } from '../theme/use-sb-theme';
import { sbMaximumLines, sbSize, sbSpacing } from '../tokens';
import { SbBadge, type SbBadgeContent } from './sb-badge';
import { SbText } from './sb-text';

/** 소식 머리 줄 내용 (#137): 상태 배지 0~1개 + 분류 · 출처 · 시간 한 줄 */
export interface SbArticleKickerContent {
  /** 상태 배지 (악용 중 > 긴급 > 널리 씀 중 1개, 없으면 글만) */
  statusBadge?: SbBadgeContent;
  /** 분류 · 출처 · 시간 */
  label: string;
}

interface SbArticleKickerProps {
  kicker: SbArticleKickerContent;
  /** 줄 오른쪽 끝에 버튼이 겹쳐 놓이는지 (SbCardMetaAction) */
  hasTrailingAction?: boolean;
}

/**
 * 소식 머리 줄 (카드·행·큰 카드 공통, 제목 위): (상태 배지) + 분류 · 출처 · 시간
 * 기본 글씨는 한 줄, 큰 글씨는 다 보임: 한 줄일 때 긴 글은 줄이고 배지는 남김. AI 번역은 아이콘 대신 행 읽기 도우미 문구로 (#257)
 */
export function SbArticleKicker({ kicker, hasTrailingAction = false }: SbArticleKickerProps) {
  const { colors } = useSbTheme();
  // 큰 글씨는 줄 제한 없음: 긴 매체 이름 뒤의 시각·날짜가 두 줄에도 잘림 (#469)
  const maximumLines = useSbFontScale('kicker') > 1 ? undefined : sbMaximumLines.singleLine;
  return (
    <View style={[styles.line, hasTrailingAction && styles.lineWithAction]}>
      {kicker.statusBadge !== undefined && <SbBadge label={kicker.statusBadge.label} tone={kicker.statusBadge.tone} />}
      <View style={styles.label}>
        <SbText variant="kicker" color={colors.tertiaryLabel} numberOfLines={maximumLines}>
          {kicker.label}
        </SbText>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  line: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
  label: { flexShrink: 1 },
  lineWithAction: { minHeight: sbSize.metaLine, paddingRight: sbSize.rowIcon + sbSpacing.small },
});
