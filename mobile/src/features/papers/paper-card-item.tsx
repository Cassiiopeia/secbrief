import { router } from 'expo-router';

import { SbArticleRow } from '@/design';

import { toPaperDetailRoute } from '../navigation/app-routes';
import type { PaperCardView } from './paper-card-view';

/** 논문 카드 1건 (기사 카드와 같은 위계: 머리 줄 > 제목 > 한 줄 요약 > 저자), 누르면 논문 상세 */
export function PaperCardItem({ cardView, density = 'card' }: { cardView: PaperCardView; density?: 'card' | 'compact' }) {
  return (
    <SbArticleRow
      density={density}
      title={cardView.title}
      secondaryLine={cardView.secondaryLine}
      kicker={cardView.kicker}
      footnote={cardView.footnote}
      translatedMarkLabel={cardView.translatedMarkLabel}
      accessibilityLabel={cardView.accessibilityLabel}
      onPress={() => router.push(toPaperDetailRoute(cardView.id))}
    />
  );
}
