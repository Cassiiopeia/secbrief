/** 앱 화면 경로 단일 원본 (app/ 아래 파일 이름과 같아야 함) */
export const APP_ROUTES = {
  home: '/',
  news: '/news',
  vulnerability: '/vulnerability',
  explore: '/explore',
  search: '/search',
  notifications: '/notifications',
  settings: '/settings',
  // 관심 기술 고르기 (탭 밖 스택 화면, #93)
  interests: '/interests',
  // 사이버위기 경보 화면 (app/alert-level.tsx, 탭 밖 스택)
  alertLevel: '/alert-level',
  // 분야·생태계 알림 받기 시트 (app/interest-tag-sheet.tsx, 아래에서 올라오는 시트, #128)
  interestTagSheet: '/interest-tag-sheet',
  // 의견 보내기·버그 제보 (app/feedback.tsx, 탭 밖 스택, #149)
  feedback: '/feedback',
} as const;

// 탭 밖 상세 경로 (app/articles/[articleId], app/notifications/[notificationId], app/notices/[noticeId] 와 같아야 함)
export type ArticleDetailRoute = `/articles/${string}`;
// 기사 상세를 열며 내려갈 구역 (?focus= 값): responseGuide 대응 모아보기 (알림 상세에서 들어옴)
export const ARTICLE_DETAIL_FOCUSES = ['responseGuide'] as const;
export type ArticleDetailFocus = (typeof ARTICLE_DETAIL_FOCUSES)[number];
export type NotificationDetailRoute = `/notifications/${string}`;
export type NoticeDetailRoute = `/notices/${string}`;
// 알림함 공지사항 칸으로 바로 여는 경로 (segment 값은 AppNotificationKind)
export type NotificationInboxRoute = typeof APP_ROUTES.notifications | `${typeof APP_ROUTES.notifications}?segment=${string}`;

export const toArticleDetailRoute = (articleId: string, focus?: ArticleDetailFocus): ArticleDetailRoute =>
  focus === undefined ? `/articles/${encodeURIComponent(articleId)}` : `/articles/${encodeURIComponent(articleId)}?focus=${focus}`;
export const toNotificationDetailRoute = (notificationId: string): NotificationDetailRoute =>
  `/notifications/${encodeURIComponent(notificationId)}`;
export const toNoticeDetailRoute = (noticeId: string): NoticeDetailRoute => `/notices/${encodeURIComponent(noticeId)}`;
/** 알림함을 그 종류 칸으로 열기 (ALERT 알림, NOTICE 공지사항) */
export const toNotificationInboxRoute = (segment: string): NotificationInboxRoute => `${APP_ROUTES.notifications}?segment=${segment}`;

/** 의견 보내기 화면 (오류 화면에서 열면 에러 코드·화면 경로를 붙임, #149) */
export const toFeedbackRoute = (errorCode?: string, screenPath?: string) => ({
  pathname: APP_ROUTES.feedback,
  params: { ...(errorCode === undefined ? {} : { errorCode }), ...(screenPath === undefined ? {} : { screenPath }) },
});
