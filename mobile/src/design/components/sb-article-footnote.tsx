import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbFullLargeTextMaximumLines } from '../theme/use-sb-large-text-maximum-lines';
import { useSbTheme } from '../theme/use-sb-theme';
import { sbSpacing, toSbMaximumFontScale } from '../tokens';
import { SbText } from './sb-text';

const FOOTNOTE_ICON_SIZE = 12;
const ZERO_WIDTH_SPACE = '\u200B';

/**
 * 소식 카드 맨 아래 작은 줄 (중간 카드·조밀한 행·큰 카드 공통): 겹친 종이 아이콘 + 흐린 글 (예: 같은 사건 관련 보도 수, 논문 저자)
 * 머리 줄(#137)을 늘리지 않으려고 따로 둠
 */
export function SbArticleFootnote({ text }: { text: string }) {
  const { colors } = useSbTheme();
  // 저자 줄 끝의 '외 N명': 큰 글씨 두 줄에도 잘림
  const maximumLines = useSbFullLargeTextMaximumLines('caption');
  return (
    <View style={styles.footnote}>
      {/* 폭 0 글자 한 줄이 칸 높이를 첫 줄과 같게 잡음 (배율·OS 별 줄 높이를 계산하지 않음) */}
      {/* 장식이라 화면 읽기에서 숨김 (빈 글자 칸에 따로 멈추지 않게) */}
      <View style={styles.iconLine} accessibilityElementsHidden importantForAccessibility="no-hide-descendants">
        <MaterialIcons
          name="library-books"
          size={FOOTNOTE_ICON_SIZE}
          color={colors.tertiaryLabel}
          maxFontSizeMultiplier={toSbMaximumFontScale('caption')}
        />
        <SbText variant="caption" color={colors.tertiaryLabel}>
          {ZERO_WIDTH_SPACE}
        </SbText>
      </View>
      <SbText variant="caption" color={colors.tertiaryLabel} numberOfLines={maximumLines}>
        {text}
      </SbText>
    </View>
  );
}

const styles = StyleSheet.create({
  footnote: { flexDirection: 'row', alignItems: 'flex-start', gap: sbSpacing.extraSmall },
  iconLine: { flexDirection: 'row', alignItems: 'center' },
});
