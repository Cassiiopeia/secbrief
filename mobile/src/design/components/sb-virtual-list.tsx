import { FlashList, type FlashListProps, type FlashListRef } from '@shopify/flash-list';
import type { Ref } from 'react';

/** 긴 목록 조작 손잡이 (자리 번호로 스크롤 등) */
export type SbVirtualListRef<Item> = FlashListRef<Item>;

/** 긴 목록 속성 (FlashList 그대로, 앱 공통 기본값만 덮음) */
export type SbVirtualListProps<Item> = FlashListProps<Item> & { ref?: Ref<SbVirtualListRef<Item>> };

// 맨 위에 새 글이 붙어도 보던 자리를 붙잡지 않음 (FlashList 2 기본값은 붙잡기: 피드·알림함은 새로고침 뒤 맨 위 새 글이 보여야 함)
const FEED_CONTENT_POSITION = { disabled: true } as const;

/**
 * 긴 목록 공통 (#142): 화면 밖 행을 다시 씀(FlashList 재활용) > 행 모양 종류별 재활용 칸(getItemType)
 * 화면은 FlashList·FlatList·SectionList 대신 이것만 씀 (규칙 테스트)
 */
export function SbVirtualList<Item>(props: SbVirtualListProps<Item>) {
  return <FlashList maintainVisibleContentPosition={FEED_CONTENT_POSITION} {...props} />;
}
