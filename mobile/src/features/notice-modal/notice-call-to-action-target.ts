import type { NoticeCallToAction } from '@/data/models/notice-modal';

import { APP_ROUTES } from '../navigation/app-routes';

/** 공지 버튼이 열 곳: 앱 화면 경로 또는 웹 주소 */
export type NoticeCallToActionTarget = { kind: 'appRoute'; route: string } | { kind: 'webUrl'; url: string };

// 공지 버튼이 여는 화면 9개 (서버 NoticeAppRoutePolicy 목록과 같음, server-contract.test 가 비교)
// 알림 받기 시트처럼 값이 있어야 열리는 화면은 넣지 않음
export const NOTICE_SCREEN_ROUTES: readonly string[] = [
  APP_ROUTES.home,
  APP_ROUTES.news,
  APP_ROUTES.vulnerability,
  APP_ROUTES.explore,
  APP_ROUTES.search,
  APP_ROUTES.notifications,
  APP_ROUTES.settings,
  APP_ROUTES.interests,
  APP_ROUTES.alertLevel,
];
const DETAIL_PATH_PATTERN = /^\/(articles|notices)\/\d{1,18}$/;
const QUERY_PATTERN = /^[A-Za-z]{1,40}=[A-Za-z0-9_-]{1,80}(&[A-Za-z]{1,40}=[A-Za-z0-9_-]{1,80})*$/;
const WEB_URL_PATTERN = /^https?:\/\/[^\s]+$/i;
const QUERY_SEPARATOR = '?';

/** 앱이 여는 경로인지 (모르는 경로는 버튼을 숨김: 새 화면을 아는 서버 + 이전 앱 빌드) */
export function isKnownAppRoute(route: string): boolean {
  const queryStart = route.indexOf(QUERY_SEPARATOR);
  const pathPart = queryStart < 0 ? route : route.slice(0, queryStart);
  const queryPart = queryStart < 0 ? undefined : route.slice(queryStart + 1);
  const isKnownPath = NOTICE_SCREEN_ROUTES.includes(pathPart) || DETAIL_PATH_PATTERN.test(pathPart);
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
