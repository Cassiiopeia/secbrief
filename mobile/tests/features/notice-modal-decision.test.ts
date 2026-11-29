/**
 * 공지 모달 고르기 (#130): 우선순위 순 첫 건, 보지 않기(번호+판, 7일) 건너뜀·만료·판 올림 재노출, 지난 기록 정리, 한 실행 1번
 */
import type { NoticeModal } from '@/data/models/notice-modal';
import { toNoticeModalSnoozeRecords } from '@/data/models/notice-modal';
import {
  NOTICE_MODAL_SNOOZE_MILLISECONDS,
  isNoticeModalSnoozed,
  pickNoticeModalToShow,
  toNoticeModalSnoozeKey,
  toSnoozeRecordsAfterSnooze,
  toUnexpiredSnoozeRecords,
} from '@/features/notice-modal/notice-modal-decision';
import { claimNoticeModalSession, resetNoticeModalSessionForTest } from '@/features/notice-modal/notice-modal-session';

const NOW = new Date('2026-11-29T00:00:00.000Z');
const toNotice = (id: number, contentVersion = 1): NoticeModal => ({ id, contentVersion, title: `공지 ${id}`, body: '본문' });

test('보지 않기 기록이 없으면 서버 순서의 첫 건', () => {
  expect(pickNoticeModalToShow([toNotice(3), toNotice(1)], {}, NOW)?.id).toBe(3);
  expect(pickNoticeModalToShow([], {}, NOW)).toBeUndefined();
});

test('보지 않기 한 첫 건은 건너뛰고 다음 건, 모두 했으면 없음', () => {
  const snoozeRecords = toSnoozeRecordsAfterSnooze({}, toNotice(3), NOW);
  expect(pickNoticeModalToShow([toNotice(3), toNotice(1)], snoozeRecords, NOW)?.id).toBe(1);
  const bothSnoozed = toSnoozeRecordsAfterSnooze(snoozeRecords, toNotice(1), NOW);
  expect(pickNoticeModalToShow([toNotice(3), toNotice(1)], bothSnoozed, NOW)).toBeUndefined();
});

test('7일이 지나면 다시 보임 (경계: 정확히 7일째 시각부터)', () => {
  const snoozeRecords = toSnoozeRecordsAfterSnooze({}, toNotice(3), NOW);
  const justBefore = new Date(NOW.getTime() + NOTICE_MODAL_SNOOZE_MILLISECONDS - 1);
  const atExpiry = new Date(NOW.getTime() + NOTICE_MODAL_SNOOZE_MILLISECONDS);
  expect(isNoticeModalSnoozed(toNotice(3), snoozeRecords, justBefore)).toBe(true);
  expect(isNoticeModalSnoozed(toNotice(3), snoozeRecords, atExpiry)).toBe(false);
});

test('관리자가 다시 보여 주기로 판을 올리면 보지 않기와 무관하게 다시 보임', () => {
  const snoozeRecords = toSnoozeRecordsAfterSnooze({}, toNotice(3, 1), NOW);
  expect(toNoticeModalSnoozeKey(toNotice(3, 2))).toBe('3:2');
  expect(pickNoticeModalToShow([toNotice(3, 2)], snoozeRecords, NOW)?.contentVersion).toBe(2);
});

test('지난 기록·깨진 시각은 정리, 저장값이 깨졌으면 빈 기록', () => {
  const records = { '1:1': '2026-11-01T00:00:00.000Z', '2:1': 'not-a-date', '3:1': '2026-12-31T00:00:00.000Z' };
  expect(toUnexpiredSnoozeRecords(records, NOW)).toEqual({ '3:1': '2026-12-31T00:00:00.000Z' });
  expect(toNoticeModalSnoozeRecords(['1:1'])).toEqual({});
  expect(toNoticeModalSnoozeRecords(null)).toEqual({});
  expect(toNoticeModalSnoozeRecords({ '1:1': 5, '2:1': '2026-12-01T00:00:00.000Z' })).toEqual({ '2:1': '2026-12-01T00:00:00.000Z' });
});

test('한 실행에 모달 고르기는 1번', () => {
  resetNoticeModalSessionForTest();
  expect(claimNoticeModalSession()).toBe(true);
  expect(claimNoticeModalSession()).toBe(false);
});
