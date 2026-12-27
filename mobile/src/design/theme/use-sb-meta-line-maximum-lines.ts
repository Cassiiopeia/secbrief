import { type SbTextVariant, sbMaximumLines } from '../tokens';
import { useSbFontScale } from './use-sb-font-scale';

/** 머리 줄·시각 줄의 줄 수: 기본 글씨는 한 줄, 큰 글씨는 두 줄 (좁은 칸에서 끝의 시각이 잘림, #450) */
export function useSbMetaLineMaximumLines(variant: SbTextVariant): number {
  const isLargeText = useSbFontScale(variant) > 1;
  return isLargeText ? sbMaximumLines.largeTextMetaLine : sbMaximumLines.singleLine;
}
