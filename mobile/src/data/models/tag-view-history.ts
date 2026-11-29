/**
 * 분야·생태계·제품을 본 기록 (#128 한 번 안내): 기기에만 저장
 * 태그 키 = 종류:code (예: FIELD:network), 본 시각은 ISO 글자
 */
export interface TagViewHistory {
  viewedAtListByTagKey: Record<string, string[]>;
  /** 안내를 닫은 태그 (다시 안 보임) */
  dismissedTagKeys: string[];
  /** 마지막으로 안내를 보인 기기 날짜 (하루 한 번까지, 예: 2026-11-29) */
  lastPromptDayKey?: string;
}

export const EMPTY_TAG_VIEW_HISTORY: TagViewHistory = { viewedAtListByTagKey: {}, dismissedTagKeys: [] };

/** 임의의 값(저장값) > 본 기록 (깨진 칸은 버림, 객체가 아니면 빈 기록) */
export function toTagViewHistory(value: unknown): TagViewHistory {
  if (typeof value !== 'object' || value === null) return EMPTY_TAG_VIEW_HISTORY;
  const { viewedAtListByTagKey, dismissedTagKeys, lastPromptDayKey } = value as Record<string, unknown>;
  const viewedAtEntries = typeof viewedAtListByTagKey === 'object' && viewedAtListByTagKey !== null ? Object.entries(viewedAtListByTagKey) : [];
  return {
    viewedAtListByTagKey: Object.fromEntries(viewedAtEntries.map(([tagKey, viewedAtList]) => [tagKey, toStrings(viewedAtList)])),
    dismissedTagKeys: toStrings(dismissedTagKeys),
    lastPromptDayKey: typeof lastPromptDayKey === 'string' ? lastPromptDayKey : undefined,
  };
}

function toStrings(value: unknown): string[] {
  return Array.isArray(value) ? value.filter((item): item is string => typeof item === 'string') : [];
}
