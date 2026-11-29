import { toLocalDayKey } from '@/core/format/notification-date-formatter';
import type { InterestTag } from '@/data/models/alert-interest';
import type { TagViewHistory } from '@/data/models/tag-view-history';

// 한 번 안내 조건 (#128 시안 d): 14일 안에 같은 태그를 3번 봄 + 아직 안 켬 + 닫은 적 없음 + 오늘 안내한 적 없음
export const TAG_PROMPT_VIEW_COUNT = 3;
const TAG_PROMPT_WINDOW_MILLISECONDS = 14 * 24 * 60 * 60 * 1000;
// 저장하는 태그 수 한도 (넘으면 가장 오래 안 본 태그부터 버림)
const TAG_HISTORY_MAXIMUM_TAG_COUNT = 50;

/** 태그 > 기록 키 (종류:code) */
export function toTagViewKey(tag: InterestTag): string {
  return `${tag.kind}:${tag.code}`;
}

/** 본 기록에 1번 더하기: 14일 지난 기록은 버리고, 태그마다 최근 3번만 남김 */
export function toHistoryWithView(history: TagViewHistory, tag: InterestTag, now: Date): TagViewHistory {
  const tagKey = toTagViewKey(tag);
  const recentViewedAtList = [...toRecentViewedAtList(history.viewedAtListByTagKey[tagKey] ?? [], now), now.toISOString()].slice(
    -TAG_PROMPT_VIEW_COUNT,
  );
  const otherEntries = Object.entries(history.viewedAtListByTagKey)
    .filter(([otherTagKey]) => otherTagKey !== tagKey)
    .map(([otherTagKey, viewedAtList]) => [otherTagKey, toRecentViewedAtList(viewedAtList, now)] as const)
    .filter(([, viewedAtList]) => viewedAtList.length > 0)
    .slice(-(TAG_HISTORY_MAXIMUM_TAG_COUNT - 1));
  return { ...history, viewedAtListByTagKey: Object.fromEntries([...otherEntries, [tagKey, recentViewedAtList]]) };
}

/** 지금 안내를 보일지 (조건 4개 모두) */
export function shouldShowTagPrompt(history: TagViewHistory, tag: InterestTag, isSubscribed: boolean, now: Date): boolean {
  const tagKey = toTagViewKey(tag);
  if (isSubscribed || history.dismissedTagKeys.includes(tagKey) || history.lastPromptDayKey === toLocalDayKey(now)) return false;
  return toRecentViewedAtList(history.viewedAtListByTagKey[tagKey] ?? [], now).length >= TAG_PROMPT_VIEW_COUNT;
}

/** 오늘 안내했음 표시 (하루 한 번까지) */
export function toHistoryWithPromptShown(history: TagViewHistory, now: Date): TagViewHistory {
  return { ...history, lastPromptDayKey: toLocalDayKey(now) };
}

/** 안내를 닫음 (이 태그는 다시 안 보임) */
export function toHistoryWithPromptDismissed(history: TagViewHistory, tag: InterestTag): TagViewHistory {
  const tagKey = toTagViewKey(tag);
  return history.dismissedTagKeys.includes(tagKey) ? history : { ...history, dismissedTagKeys: [...history.dismissedTagKeys, tagKey] };
}

// 14일 안의 기록만 (읽을 수 없는 시각은 버림)
function toRecentViewedAtList(viewedAtList: string[], now: Date): string[] {
  return viewedAtList.filter((viewedAt) => {
    const viewedAtMilliseconds = Date.parse(viewedAt);
    return !Number.isNaN(viewedAtMilliseconds) && now.getTime() - viewedAtMilliseconds <= TAG_PROMPT_WINDOW_MILLISECONDS;
  });
}
