import { useQuery } from '@tanstack/react-query';
import { useMemo, useState, type ReactNode } from 'react';
import { StyleSheet, Text } from 'react-native';

import { UNKNOWN_ERROR_CODE } from '@/core/error/app-failure';
import { fetchSecurityGlossary, type SecurityGlossaryTerm } from '@/data/sources/security-glossary-source';
import { SbBottomSheet, SbText, showSbToast, useSbAllowsFontScaling, useSbTheme } from '@/design';

import { openOriginalArticle } from '../articles/open-original-article';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { createGlossaryMatcher } from './security-glossary-matches';

export function useBriefingGlossary() {
  const { colors } = useSbTheme();
  // 밑줄 낱말은 SbText 안에 겹친 Text (본문 글자들은 확대 한도가 같음)
  const allowsFontScaling = useSbAllowsFontScaling('reading');
  const [selected, setSelected] = useState<SecurityGlossaryTerm>();
  const { data } = useQuery({
    queryKey: ['security-glossary'],
    queryFn: fetchSecurityGlossary,
    staleTime: QUERY_STALE_MILLISECONDS.reference,
    retry: false,
  });
  const findMatches = useMemo(() => createGlossaryMatcher(data ?? []), [data]);

  function renderText(text: string): ReactNode {
    const matches = findMatches(text);
    if (matches.length === 0) return text;

    const result: ReactNode[] = [];
    let offset = 0;
    for (const match of matches) {
      result.push(text.slice(offset, match.offset));
      result.push(
        <Text
          key={match.offset}
          accessibilityRole="button"
          accessibilityLabel={`${match.text} 뜻 보기`}
          allowFontScaling={allowsFontScaling}
          style={styles.term}
          onPress={() => setSelected(match.term)}>
          {match.text}
        </Text>,
      );
      offset = match.offset + match.text.length;
    }
    result.push(text.slice(offset));
    return result;
  }

  const dismiss = () => setSelected(undefined);
  const sheet = selected === undefined ? null : (
    <SbBottomSheet
      isVisible
      title={selected.name}
      dismissAccessibilityLabel="용어 풀이 닫기"
      onDismiss={dismiss}
      secondaryAction={{
        label: '공식 출처 보기',
        onPress: () => void openOriginalArticle(selected.sourceUrl)
          .catch(() => showSbToast(`출처를 열지 못했어요. (${UNKNOWN_ERROR_CODE})`)),
      }}
      primaryAction={{ label: '닫기', onPress: dismiss }}>
      <SbText variant="reading" color={colors.label}>{selected.definition}</SbText>
    </SbBottomSheet>
  );

  return { renderText, sheet };
}

const styles = StyleSheet.create({
  term: { textDecorationLine: 'underline' },
});
