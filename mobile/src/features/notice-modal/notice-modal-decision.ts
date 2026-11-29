import type { NoticeModal, NoticeModalSnoozeRecords } from '@/data/models/notice-modal';

/** "일주일간 보지 않기" 유지 시간 (7일, 밀리초) */
export const NOTICE_MODAL_SNOOZE_MILLISECONDS = 7 * 24 * 60 * 60 * 1000;

/** 보지 않기 기록 키: "번호:판" (관리자가 다시 보여 주기로 판을 올리면 다른 키라 다시 보임) */
export function toNoticeModalSnoozeKey(notice: Pick<NoticeModal, 'id' | 'contentVersion'>): string {
  return `${notice.id}:${notice.contentVersion}`;
}

/** 이 공지(번호+판)를 지금 건너뛸지: 기록이 있고 다시 보일 시각이 아직 안 됨 (깨진 시각은 지난 것으로) */
export function isNoticeModalSnoozed(notice: NoticeModal, snoozeRecords: NoticeModalSnoozeRecords, now: Date): boolean {
  const snoozedUntil = Date.parse(snoozeRecords[toNoticeModalSnoozeKey(notice)] ?? '');
  return Number.isFinite(snoozedUntil) && snoozedUntil > now.getTime();
}

/**
 * 띄울 공지 1건: 서버 순서(우선순위 순)에서 보지 않기 하지 않은 첫 건, 없으면 없음
 * 한 실행에 1번만 부름 (같은 실행에서 다시 띄우지 않는 것은 notice-modal-session)
 */
export function pickNoticeModalToShow(
  candidates: NoticeModal[],
  snoozeRecords: NoticeModalSnoozeRecords,
  now: Date,
): NoticeModal | undefined {
  return candidates.find((candidate) => !isNoticeModalSnoozed(candidate, snoozeRecords, now));
}

/** 보지 않기 누른 뒤 기록: 지난 기록 정리 + 이 공지는 지금부터 7일 뒤까지 */
export function toSnoozeRecordsAfterSnooze(
  snoozeRecords: NoticeModalSnoozeRecords,
  notice: NoticeModal,
  now: Date,
): NoticeModalSnoozeRecords {
  return {
    ...toUnexpiredSnoozeRecords(snoozeRecords, now),
    [toNoticeModalSnoozeKey(notice)]: new Date(now.getTime() + NOTICE_MODAL_SNOOZE_MILLISECONDS).toISOString(),
  };
}

/** 지난 기록·깨진 시각 빼기 (기기 저장이 끝없이 늘지 않게) */
export function toUnexpiredSnoozeRecords(snoozeRecords: NoticeModalSnoozeRecords, now: Date): NoticeModalSnoozeRecords {
  return Object.fromEntries(
    Object.entries(snoozeRecords).filter(([, snoozedUntilText]) => {
      const snoozedUntil = Date.parse(snoozedUntilText);
      return Number.isFinite(snoozedUntil) && snoozedUntil > now.getTime();
    }),
  );
}
