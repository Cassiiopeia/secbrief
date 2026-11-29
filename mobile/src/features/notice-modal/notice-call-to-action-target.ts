import type { NoticeCallToAction } from '@/data/models/notice-modal';

import { APP_ROUTES } from '../navigation/app-routes';

/** 공지 버튼이 열 곳: 앱 화면 경로 또는 웹 주소 */
export type NoticeCallToActionTarget = { kind: 'appRoute'; route: string } | { kind: 'webUrl'; url: string };

// 앱 화면 경로 규칙 (서버 NoticeAppRoutePolicy 와 같음): 화면 9개(APP_ROUTES) + 상세 2종 + 선택 쿼리
const SCREEN_ROUTES: readonly string[] = Object.values(APP_ROUTES);
const DETAIL_PATH_PATTERN = /^\/(articles|notices)\/\d{1,18}$/;
const QUERY_PATTERN = /^[A-Za-z]{1,40}=[A-Za-z0-9_-]{1,80}(&[A-Za-z]{1,40}=[A-Za-z0-9_-]{1,80})*$/;
const WEB_URL_PATTERN = /^https?:\/\/[^\s]+$/i;
const QUERY_SEPARATOR = '?';

/** 앱이 여는 경로인지 (모르는 경로는 버튼을 숨김: 새 화면을 아는 서버 + 이전 앱 빌드) */
export function isKnownAppRoute(route: string): boolean {
  const queryStart = route.indexOf(QUERY_SEPARATOR);
  const pathPart = queryStart < 0 ? route : route.slice(0, queryStart);
  const queryPart = queryStart < 0 ? undefined : route.slice(queryStart + 1);
  const isKnownPath = SCREEN_ROUTES.includes(pathPart) || DETAIL_PATH_PATTERN.test(pathPart);
  return isKnownPath && (queryPart === undefined || QUERY_PATTERN.test(queryPart));
}

/** 버튼 > 열 곳 (없거나 모르는 경로·http(s) 아닌 주소면 없음 > 버튼 숨김) */
export function toNoticeCallToActionTarget(callToAction: NoticeCallToAction | undefined): NoticeCallToActionTarget | undefined {
  if (callToAction === undefined) return undefined;
  if (callToAction.kind === 'APP_ROUTE') {
    return isKnownAppRoute(callToAction.target) ? { kind: 'appRoute', route: callToAction.target } : undefined;
  }
  return WEB_URL_PATTERN.test(callToAction.target) ? { kind: 'webUrl', url: callToAction.target } : undefined;
}
