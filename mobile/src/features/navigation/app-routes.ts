/** 앱 화면 경로 단일 원본 (app/ 아래 파일 이름과 같아야 함) */
export const APP_ROUTES = {
  home: '/',
  news: '/news',
  vulnerability: '/vulnerability',
  explore: '/explore',
  // 보안 논문 탭 (#193) > 주간 트렌드 (app/papers/trends.tsx, 탭 밖 스택)
  papers: '/papers',
  paperTrends: '/papers/trends',
  search: '/search',
  notifications: '/notifications',
  // 하단 프로필 탭 (#241) > 최근 본 소식 모두 보기 (app/profile/recent.tsx, 탭 밖 스택)
  profile: '/profile',
  recentArticles: '/profile/recent',
  // 설정 (app/settings.tsx, 탭 밖 스택, 프로필 톱니에서 엶 #241) > 계정 삭제 (app/account-delete.tsx)
  settings: '/settings',
  accountDelete: '/account-delete',
  // 관심 기술 고르기 (탭 밖 스택 화면, #93)
  interests: '/interests',
  // 사이버위기 경보 화면 (app/alert-level.tsx, 탭 밖 스택)
  alertLevel: '/alert-level',
  // 분야·생태계 알림 받기 시트 (app/interest-tag-sheet.tsx, 아래에서 올라오는 시트, #128)
  interestTagSheet: '/interest-tag-sheet',
  // 의견 보내기·버그 제보 (app/feedback.tsx, 탭 밖 스택, #149)
  feedback: '/feedback',
  // 수집 출처 (app/collect-sources.tsx, 설정의 요약 행에서 엶 #230)
  collectSources: '/collect-sources',
} as const;

// 탭 밖 상세 경로 (app/articles/[articleId], app/notifications/[notificationId], app/notices/[noticeId] 와 같아야 함)
export type ArticleDetailRoute = `/articles/${string}`;
// 기사 상세를 열며 내려갈 구역 (?focus= 값): responseGuide 대응 모아보기 (알림 상세에서 들어옴)
export const ARTICLE_DETAIL_FOCUSES = ['responseGuide'] as const;
export type ArticleDetailFocus = (typeof ARTICLE_DETAIL_FOCUSES)[number];
export type NotificationDetailRoute = `/notifications/${string}`;
export type NoticeDetailRoute = `/notices/${string}`;
// 논문 상세 (app/papers/[paperId]), 논문 묶음 알림 (app/papers/digest/[notificationId], #193)
export type PaperDetailRoute = `/papers/${string}`;
export type PaperDigestRoute = `/papers/digest/${string}`;
// 알림함 공지사항 칸으로 바로 여는 경로 (segment 값은 AppNotificationKind)
export type NotificationInboxRoute = typeof APP_ROUTES.notifications | `${typeof APP_ROUTES.notifications}?segment=${string}`;

export const toArticleDetailRoute = (articleId: string, focus?: ArticleDetailFocus): ArticleDetailRoute =>
  focus === undefined ? `/articles/${encodeURIComponent(articleId)}` : `/articles/${encodeURIComponent(articleId)}?focus=${focus}`;
export const toNotificationDetailRoute = (notificationId: string): NotificationDetailRoute =>
  `/notifications/${encodeURIComponent(notificationId)}`;
export const toNoticeDetailRoute = (noticeId: string): NoticeDetailRoute => `/notices/${encodeURIComponent(noticeId)}`;
export const toPaperDetailRoute = (paperId: string): PaperDetailRoute => `/papers/${encodeURIComponent(paperId)}`;
export const toPaperDigestRoute = (notificationId: string): PaperDigestRoute => `/papers/digest/${encodeURIComponent(notificationId)}`;
/** 주간 트렌드 (주를 주지 않으면 가장 최근 주) */
export const toPaperTrendRoute = (weekStartDate?: string) => ({
  pathname: APP_ROUTES.paperTrends,
  params: weekStartDate === undefined ? {} : { weekStartDate },
});
/** 알림함을 그 종류 칸으로 열기 (ALERT 알림, NOTICE 공지사항) */
export const toNotificationInboxRoute = (segment: string): NotificationInboxRoute => `${APP_ROUTES.notifications}?segment=${segment}`;

/** 의견 보내기 화면 (오류 화면에서 열면 에러 코드·화면 경로를 붙임, #149) */
export const toFeedbackRoute = (errorCode?: string, screenPath?: string) => ({
  pathname: APP_ROUTES.feedback,
  params: { ...(errorCode === undefined ? {} : { errorCode }), ...(screenPath === undefined ? {} : { screenPath }) },
});
