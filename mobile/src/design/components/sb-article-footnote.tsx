import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import { useSbFontScale } from '../theme/use-sb-font-scale';
import { useSbTheme } from '../theme/use-sb-theme';
import { sbMaximumLines, sbSpacing, sbTypography } from '../tokens';
import { SbText } from './sb-text';

const FOOTNOTE_ICON_SIZE = 12;

/**
 * 소식 카드 맨 아래 작은 줄 (중간 카드·조밀한 행·큰 카드 공통): 겹친 종이 아이콘 + 흐린 글 (예: 같은 사건 관련 보도 수, 논문 저자)
 * 머리 줄(#137)을 늘리지 않으려고 따로 둠
 */
export function SbArticleFootnote({ text }: { text: string }) {
  const { colors } = useSbTheme();
  // 큰 글씨는 줄 제한 없음: 저자 줄 끝의 '외 N명' 이 두 줄에도 잘림 (#469)
  const maximumLines = useSbFontScale('caption') > 1 ? undefined : sbMaximumLines.singleLine;
  return (
    <View style={styles.footnote}>
      <View style={styles.icon}>
        <MaterialIcons name="library-books" size={FOOTNOTE_ICON_SIZE} color={colors.tertiaryLabel} />
      </View>
      <SbText variant="caption" color={colors.tertiaryLabel} numberOfLines={maximumLines}>
        {text}
      </SbText>
    </View>
  );
}

const styles = StyleSheet.create({
  footnote: { flexDirection: 'row', alignItems: 'flex-start', gap: sbSpacing.extraSmall },
  icon: { height: sbTypography.caption.lineHeight, justifyContent: 'center' },
});
