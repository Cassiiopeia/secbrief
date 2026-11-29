/**
 * 같은 분야 3번째 볼 때 한 번 안내 (#128 시안 d): 14일 안 3번, 아직 안 켬, 닫은 적 없음, 하루 한 번까지
 */
import { EMPTY_TAG_VIEW_HISTORY, toTagViewHistory } from '@/data/models/tag-view-history';
import {
  shouldShowTagPrompt,
  toHistoryWithPromptDismissed,
  toHistoryWithPromptShown,
  toHistoryWithView,
  toTagViewKey,
} from '@/features/interests/tag-view-prompt-rule';

const TAG = { kind: 'FIELD', code: 'sample-field' } as const;
const DAY_MILLISECONDS = 24 * 60 * 60 * 1000;
const NOW = new Date(2026, 10, 29, 12, 0);
const daysAgo = (days: number) => new Date(NOW.getTime() - days * DAY_MILLISECONDS);

const viewedThreeTimes = () => [daysAgo(2), daysAgo(1), NOW].reduce((history, viewedAt) => toHistoryWithView(history, TAG, viewedAt), EMPTY_TAG_VIEW_HISTORY);

test('3번째 볼 때 보이고, 2번까지는 안 보임', () => {
  const twice = [daysAgo(1), NOW].reduce((history, viewedAt) => toHistoryWithView(history, TAG, viewedAt), EMPTY_TAG_VIEW_HISTORY);
  expect(shouldShowTagPrompt(twice, TAG, false, NOW)).toBe(false);
  expect(shouldShowTagPrompt(viewedThreeTimes(), TAG, false, NOW)).toBe(true);
});

test('14일 지난 기록은 세지 않음', () => {
  const history = [daysAgo(20), daysAgo(15), NOW].reduce((current, viewedAt) => toHistoryWithView(current, TAG, viewedAt), EMPTY_TAG_VIEW_HISTORY);
  expect(shouldShowTagPrompt(history, TAG, false, NOW)).toBe(false);
  expect(history.viewedAtListByTagKey[toTagViewKey(TAG)]).toHaveLength(1);
});

test('이미 켰거나, 닫았거나, 오늘 안내했으면 안 보임', () => {
  const history = viewedThreeTimes();
  expect(shouldShowTagPrompt(history, TAG, true, NOW)).toBe(false);
  expect(shouldShowTagPrompt(toHistoryWithPromptDismissed(history, TAG), TAG, false, NOW)).toBe(false);
  const shownToday = toHistoryWithPromptShown(history, NOW);
  expect(shouldShowTagPrompt(shownToday, TAG, false, NOW)).toBe(false);
  // 다음 날 다시 3번 보면 다시 보임 (닫지 않았으면)
  const tomorrow = new Date(NOW.getTime() + DAY_MILLISECONDS);
  expect(shouldShowTagPrompt(toHistoryWithView(shownToday, TAG, tomorrow), TAG, false, tomorrow)).toBe(true);
});

test('다른 태그 기록은 그대로, 태그마다 최근 3번만', () => {
  const otherTag = { kind: 'ECOSYSTEM', code: 'sample-ecosystem' } as const;
  const history = toHistoryWithView(toHistoryWithView(viewedThreeTimes(), otherTag, NOW), TAG, NOW);
  expect(history.viewedAtListByTagKey[toTagViewKey(TAG)]).toHaveLength(3);
  expect(history.viewedAtListByTagKey[toTagViewKey(otherTag)]).toHaveLength(1);
});

test('저장값 읽기: 깨진 값은 빈 기록, 글자 아닌 칸은 버림', () => {
  expect(toTagViewHistory('broken')).toEqual(EMPTY_TAG_VIEW_HISTORY);
  expect(toTagViewHistory({ viewedAtListByTagKey: { 'FIELD:a': ['2026-11-29T00:00:00.000Z', 3] }, dismissedTagKeys: [1, 'FIELD:b'] })).toEqual({
    viewedAtListByTagKey: { 'FIELD:a': ['2026-11-29T00:00:00.000Z'] },
    dismissedTagKeys: ['FIELD:b'],
    lastPromptDayKey: undefined,
  });
});
