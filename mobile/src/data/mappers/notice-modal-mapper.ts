import {
  NOTICE_CALL_TO_ACTION_KINDS,
  type NoticeCallToAction,
  type NoticeCallToActionKind,
  type NoticeImage,
  type NoticeModal,
} from '../models/notice-modal';
import { isObject, toNonBlankText } from './unknown-value-guards';

/** 서버 모달 후보 응답 (GET /api/v1/notices/modal): {notices: [...]} */
export interface NoticeModalListApiResponse {
  notices?: unknown;
}

// 이미지 경로 모양: 서버 상대 경로만 (다른 곳 주소를 그리지 않음)
const NOTICE_IMAGE_PATH_PATTERN = /^\/api\/v1\/notices\/\d+\/image(\?[A-Za-z0-9=_&-]*)?$/;
const WEB_URL_PATTERN = /^https?:\/\/[^\s]+$/i;

/** 모달 후보 응답 > 모달 공지 목록 (서버 순서 = 우선순위 순, 형식이 틀린 건 버림) */
export function toNoticeModals(response: NoticeModalListApiResponse): NoticeModal[] {
  if (!Array.isArray(response.notices)) return [];
  return response.notices.flatMap((notice): NoticeModal[] => {
    const noticeModal = toNoticeModal(notice);
    return noticeModal === undefined ? [] : [noticeModal];
  });
}

/** 모달 공지 1건 (번호·판·제목·본문이 없으면 버림, 이미지·버튼은 틀리면 없음으로) */
export function toNoticeModal(value: unknown): NoticeModal | undefined {
  if (!isObject(value)) return undefined;
  const id = toPositiveInteger(value.id);
  const contentVersion = toPositiveInteger(value.contentVersion);
  const title = toNonBlankText(value.title);
  if (id === undefined || contentVersion === undefined || title === undefined || typeof value.body !== 'string') return undefined;
  return {
    id,
    contentVersion,
    title,
    body: value.body,
    image: toNoticeImage(value.image),
    callToAction: toNoticeCallToAction(value.callToAction),
  };
}

/** 이미지 응답 > 이미지 (경로가 서버 공지 이미지 모양이고 크기가 양수일 때만) */
export function toNoticeImage(value: unknown): NoticeImage | undefined {
  if (!isObject(value)) return undefined;
  const path = toNonBlankText(value.path);
  const width = toPositiveInteger(value.width);
  const height = toPositiveInteger(value.height);
  if (path === undefined || !NOTICE_IMAGE_PATH_PATTERN.test(path) || width === undefined || height === undefined) return undefined;
  return { path, width, height, altText: toNonBlankText(value.altText) };
}

/** 버튼 응답 > 버튼 (종류를 모르거나 대상·글자가 없으면 없음, 웹 주소는 http·https 만) */
export function toNoticeCallToAction(value: unknown): NoticeCallToAction | undefined {
  if (!isObject(value)) return undefined;
  const kind = toCallToActionKind(value.kind);
  const label = toNonBlankText(value.label);
  const target = toNonBlankText(value.target);
  if (kind === undefined || label === undefined || target === undefined) return undefined;
  if (kind === 'WEB_URL' && !WEB_URL_PATTERN.test(target)) return undefined;
  return { kind, label, target };
}

function toCallToActionKind(value: unknown): NoticeCallToActionKind | undefined {
  return NOTICE_CALL_TO_ACTION_KINDS.find((kind) => kind === value);
}

function toPositiveInteger(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isInteger(value) && value > 0 ? value : undefined;
}
