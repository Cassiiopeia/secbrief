import type { ViewStyle } from 'react-native';

import type { SbColors } from './sb-colors';
import { sbRadius } from './sb-radius';

/** 판·줄 선 굵기 */
export const sbLineWidth = 1;

/** 판 모양 원본: 한 단 올라온 바탕 + 1px 선 + 모서리 (그림자 없음). 카드·설정 묶음·통계 판이 함께 씀 */
export function toSbPanelStyle(colors: SbColors): ViewStyle {
  return { backgroundColor: colors.surface, borderWidth: sbLineWidth, borderColor: colors.separator, borderRadius: sbRadius.tile };
}
