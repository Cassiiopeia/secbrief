/**
 * 소식 목록 광고 자리 규칙 (#231): 앞 6건은 광고 없음 > 6건 뒤 첫 광고 > 15건마다 1개 > 목록 하나에 최대 3개
 * 읽기를 끊지 않게 목록 맨 위·대표 카드 자리에는 두지 않음
 */

// 첫 광고 앞에 보일 소식 수 (건)
export const FEED_AD_FIRST_AFTER_COUNT = 6;
// 광고 사이 소식 수 (건)
export const FEED_AD_INTERVAL_COUNT = 15;
// 목록 하나에 넣는 광고 상한 (개)
export const FEED_AD_MAXIMUM_COUNT = 3;

/** 목록 칸: 소식 또는 광고 자리 (광고 자리 번호 0부터) */
export type FeedCell<Item> = { kind: 'item'; item: Item; itemIndex: number } | { kind: 'ad'; adSlotIndex: number };

/** 소식 목록 > 광고 자리를 끼운 칸 목록 (isAdShown false 면 소식만) */
export function toFeedCellsWithAds<Item>(items: Item[], isAdShown: boolean): FeedCell<Item>[] {
  const cells: FeedCell<Item>[] = [];
  let adSlotIndex = 0;
  items.forEach((item, itemIndex) => {
    cells.push({ kind: 'item', item, itemIndex });
    const shownItemCount = itemIndex + 1;
    if (isAdShown && adSlotIndex < FEED_AD_MAXIMUM_COUNT && isAdSlotAfter(shownItemCount)) {
      cells.push({ kind: 'ad', adSlotIndex });
      adSlotIndex += 1;
    }
  });
  return cells;
}

/** 이 수만큼 소식을 보인 뒤가 광고 자리인지 (마지막 소식 뒤도 광고 자리면 넣음: 다음 페이지가 이어짐) */
function isAdSlotAfter(shownItemCount: number): boolean {
  if (shownItemCount < FEED_AD_FIRST_AFTER_COUNT) return false;
  return (shownItemCount - FEED_AD_FIRST_AFTER_COUNT) % FEED_AD_INTERVAL_COUNT === 0;
}
