import { StyleSheet, View } from 'react-native';

import { useSbTheme } from '../theme/use-sb-theme';
import { sbSpacing, sbTypography } from '../tokens';
import type { SbIconName } from './sb-bottom-tab-bar';
import { SbCapsLabel } from './sb-caps-label';
import { SbIconButton } from './sb-icon-button';
import { SbText } from './sb-text';

/** 머리 오른쪽 아이콘 버튼 (예: 검색, 알림 종) */
export interface SbMastheadAction {
  iconName: SbIconName;
  accessibilityLabel: string;
  onPress: () => void;
  /** 안 본 글 점 */
  hasDot?: boolean;
}

interface SbMastheadProps {
  /** 예: ['SEC', 'BRIEF'] */
  titleLines: string[];
  /** 예: ['11.20 FRI', '오늘 12건'] */
  trailingLines?: string[];
  /** 오른쪽 아이콘 버튼들 (왼쪽부터 순서대로, 마지막이 맨 오른쪽) */
  actions?: SbMastheadAction[];
}

/** 화면 머리: 왼쪽 큰 제목(여러 줄) + 오른쪽 고정폭 라벨(날짜, 건수 등) + (아이콘 버튼들) */
export function SbMasthead({ titleLines, trailingLines = [], actions = [] }: SbMastheadProps) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.row}>
      <View style={styles.title} accessibilityRole="header">
        {titleLines.map((line, lineIndex) => (
          <View key={line} style={lineIndex > 0 && styles.nextTitleLine}>
            <SbText variant="masthead" color={colors.label}>
              {line}
            </SbText>
          </View>
        ))}
      </View>
      <View style={styles.trailing}>
        {trailingLines.map((line) => (
          <SbCapsLabel key={line} text={line} color={colors.label} />
        ))}
      </View>
      {actions.length > 0 && (
        <View style={styles.actions}>
          {actions.map((action) => (
            <SbIconButton
              key={action.iconName}
              iconName={action.iconName}
              accessibilityLabel={action.accessibilityLabel}
              onPress={action.onPress}
              hasDot={action.hasDot}
            />
          ))}
        </View>
      )}
    </View>
  );
}

// 시안 줄 간격 (글자 크기 x 0.9). 줄높이는 글자가 잘리지 않게 글꼴 기본값 이상이라 남는 만큼 줄을 겹침 (#244)
const TITLE_LINE_PITCH_RATIO = 0.9;
const TITLE_LINE_OVERLAP = sbTypography.masthead.lineHeight - Math.round(sbTypography.masthead.fontSize * TITLE_LINE_PITCH_RATIO);

const styles = StyleSheet.create({
  row: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    gap: sbSpacing.small,
    paddingHorizontal: sbSpacing.pageHorizontal,
    // 첫 줄 칸 위쪽 빈 줄높이만큼 덜어 글자 위치를 시안과 같게
    paddingTop: sbSpacing.large - TITLE_LINE_OVERLAP,
    paddingBottom: sbSpacing.compact,
  },
  title: { flex: 1 },
  // 둘째 줄부터 위 줄에 겹쳐 시안 간격 유지 (글자는 각 줄 칸 안이라 잘리지 않음)
  nextTitleLine: { marginTop: -TITLE_LINE_OVERLAP },
  trailing: { alignItems: 'flex-end' },
  // 아이콘 버튼의 터치 여백만큼 오른쪽·아래로 내밀어 아이콘을 글 끝선에 맞춤
  actions: { flexDirection: 'row', marginRight: -sbSpacing.small, marginBottom: -sbSpacing.small },
});
