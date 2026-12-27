import { type SbTextVariant, sbMaximumLines } from '../tokens';
import { useSbFontScale } from './use-sb-font-scale';

/** 한 줄 글(머리 줄·시각·버튼)의 줄 수: 기본 글씨는 한 줄, 큰 글씨는 두 줄 (좁은 칸에서 끝이 잘림, #450) */
export function useSbLargeTextMaximumLines(variant: SbTextVariant): number {
  const isLargeText = useSbFontScale(variant) > 1;
  return isLargeText ? sbMaximumLines.largeTextWrappedLine : sbMaximumLines.singleLine;
}
