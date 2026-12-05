
import { useSbTheme } from '../theme/use-sb-theme';
import { sbMaximumLines } from '../tokens';
import { SB_ORIGINAL_TITLE_PREFIX } from './sb-original-title-line';
import { SbText } from './sb-text';

/**
 * 소식 제목 아래 작은 줄 2종: summary AI 한 줄 요약(2줄까지, 보조 글자색), reference '원문 제목 · 원문'(한 줄, 흐린 글자색)
 * AI 표시 아이콘 없음: 읽기 도우미는 행 문구로 'AI 요약'을 읽음 (#257)
 */
export interface SbArticleSecondaryLine {
  text: string;
  tone: 'summary' | 'reference';
}

/** 소식 제목 아래 작은 줄 (중간 카드·조밀한 행·큰 카드 공통) */
export function SbArticleSecondaryLineText({ secondaryLine }: { secondaryLine: SbArticleSecondaryLine }) {
  const { colors } = useSbTheme();
  if (secondaryLine.tone === 'reference') {
    return (
      <SbText variant="caption" color={colors.tertiaryLabel} numberOfLines={sbMaximumLines.singleLine}>
        {`${SB_ORIGINAL_TITLE_PREFIX}${secondaryLine.text}`}
      </SbText>
    );
  }
  return (
    <SbText variant="caption" color={colors.secondaryLabel} numberOfLines={sbMaximumLines.articleSummary}>
      {secondaryLine.text}
    </SbText>
  );
}
