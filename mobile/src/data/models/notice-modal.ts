/**
 * 공지 모달·공지 상세 공용 형태 (#130): 이미지, 버튼, 모달 후보 1건, 모달 집계 사건, "일주일간 보지 않기" 기록
 */

/** 버튼이 여는 곳 2종 (서버 NoticeCallToActionKind 이름): APP_ROUTE 앱 화면, WEB_URL 웹 주소 */
export const NOTICE_CALL_TO_ACTION_KINDS = ['APP_ROUTE', 'WEB_URL'] as const;
export type NoticeCallToActionKind = (typeof NOTICE_CALL_TO_ACTION_KINDS)[number];

/** 모달 집계 사건 4개 (서버 NoticeModalEvent 이름): 보임, 닫기, 일주일간 보지 않기, 버튼 누름 */
export const NOTICE_MODAL_EVENTS = ['SHOWN', 'CLOSED', 'SNOOZED', 'CTA_TAPPED'] as const;
export type NoticeModalEvent = (typeof NOTICE_MODAL_EVENTS)[number];

/** 공지 이미지: 서버 경로(/api/v1/notices/{id}/image?v=…), 가로·세로 픽셀(비율 자리), 화면 읽기 설명 */
export interface NoticeImage {
  path: string;
  width: number;
  height: number;
  altText?: string;
}

/** 공지 버튼: 여는 곳 종류, 보일 글자(서버가 기본 글자를 채움), 대상(앱 경로·웹 주소) */
export interface NoticeCallToAction {
  kind: NoticeCallToActionKind;
  label: string;
  target: string;
}

/** 앱 실행 시 모달 공지 1건 (보지 않기 기록은 번호 + 내용 판 기준) */
export interface NoticeModal {
  id: number;
  contentVersion: number;
  title: string;
  /** 줄바꿈 그대로 */
  body: string;
  image?: NoticeImage;
  callToAction?: NoticeCallToAction;
}

/** 보지 않기 기록: "번호:판" > 다시 보일 시각(ISO), 예: {"41:2":"2026-12-06T09:00:00.000Z"} */
export type NoticeModalSnoozeRecords = Record<string, string>;

/** 저장값 > 보지 않기 기록 (글자 값만 남김, 객체가 아니면 빈 기록) */
export function toNoticeModalSnoozeRecords(storedValue: unknown): NoticeModalSnoozeRecords {
  if (typeof storedValue !== 'object' || storedValue === null || Array.isArray(storedValue)) return {};
  return Object.fromEntries(
    Object.entries(storedValue).filter((entry): entry is [string, string] => typeof entry[1] === 'string'),
  );
}
