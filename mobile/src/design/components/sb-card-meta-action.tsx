import type { ReactNode } from 'react';
import { StyleSheet, View } from 'react-native';

import { sbSize, sbSpacing } from '../tokens';

interface SbCardMetaActionProps {
  /** 머리 줄이 놓인 자리: row 소식 행 카드, railCover·wideCover 큰 카드의 그림 아래 */
  placement: 'row' | 'railCover' | 'wideCover';
  children: ReactNode;
}

// 44 누름 상자 위치 = 머리 줄 위쪽 - 줄보다 큰 만큼의 절반
const toBoxTop = (lineTop: number) => lineTop - (sbSize.minimumTouchTarget - sbSize.metaLine) / 2;
// 44 누름 상자 가운데를 머리 줄 가운데에, 보이는 아이콘 오른쪽 끝을 카드 안쪽 여백에 맞춤
const BOX_RIGHT = sbSpacing.medium - (sbSize.minimumTouchTarget - sbSize.rowIcon) / 2;

/**
 * 카드 머리 줄 오른쪽 끝 버튼 (예: 저장, #240): 카드 누름 영역 위에 겹쳐 둠 (누를 수 있는 것 안에 넣지 않음, 카드 높이·제목 너비 그대로)
 * 머리 줄은 SbArticleKicker hasTrailingAction 으로 이 자리를 비움
 */
export function SbCardMetaAction({ placement, children }: SbCardMetaActionProps) {
  return <View style={[styles.box, styles[placement]]}>{children}</View>;
}

const styles = StyleSheet.create({
  box: { position: 'absolute', right: BOX_RIGHT },
  row: { top: toBoxTop(sbSpacing.medium) },
  railCover: { top: toBoxTop(sbSize.railCoverHeight + sbSpacing.medium) },
  wideCover: { top: toBoxTop(sbSize.wideCoverHeight + sbSpacing.medium) },
});
