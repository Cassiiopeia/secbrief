import type { AlertCategory } from './alert-category';
import type { BriefingItem } from './briefing-item';
import type { NoticeCallToAction, NoticeImage } from './notice-modal';
import type { ResponseGuideItem } from './response-guide';

/**
 * 알림 기록 종류 5개 (서버 NotificationKind 이름): ALERT 긴급 알림 기록, NOTICE 공지사항, DIGEST 아침 요약(기기 1대 전용, #93),
 * PAPER_DIGEST 새 논문 묶음(기기 1대 전용, 논문 묶음 화면으로 엶, #193),
 * FOLLOWED_STORY_UPDATE 관심 사안 새 소식(기기 1대 전용, 가장 최근 기사 상세로 엶, #240)
 * CVE_CHANGE 구독한 CVE 변경(기기 1대 전용, 그 CVE 기사 상세로 엶, #327)
 * 알림함 목록 칸은 ALERT·NOTICE 2개 (기기 전용 3종은 푸시로만 엶)
 */
export const APP_NOTIFICATION_KINDS = ['ALERT', 'NOTICE', 'DIGEST', 'PAPER_DIGEST', 'FOLLOWED_STORY_UPDATE', 'CVE_CHANGE'] as const;
export type AppNotificationKind = (typeof APP_NOTIFICATION_KINDS)[number];
export const INBOX_NOTIFICATION_KINDS = ['ALERT', 'NOTICE'] as const satisfies readonly AppNotificationKind[];
export type InboxNotificationKind = (typeof INBOX_NOTIFICATION_KINDS)[number];

/**
 * 목록용 요약 (#124, 긴급 알림·아침 요약만): 대표 제품·회사 이름, 대표 기사 한 줄 결론, 최고 CVSS, 악용 중 포함
 * 서버가 기사에서 계산한 값 그대로 (이전 서버는 없음)
 */
export interface AppNotificationHighlight {
  leadSubjectName?: string;
  leadOneLine?: string;
  maximumCvssScore?: number;
  hasExploitedArticle: boolean;
}

/** 알림함 목록 한 줄 */
export interface AppNotificationSummary {
  id: number;
  kind: AppNotificationKind;
  /** 대표 알림 종류 (공지사항은 없음) */
  alertCategory?: AlertCategory;
  /** 묶음에 든 알림 종류 전체 (중요한 순, 공지사항은 빈 목록) */
  alertCategories: AlertCategory[];
  title: string;
  /** 긴급 알림: 푸시 본문, 공지사항: 본문 앞부분 */
  body: string;
  leadArticleId?: number;
  /** 대표 기사 제목 (한국어 제목 우선) */
  leadArticleTitle?: string;
  /** 묶음 기사 수 (공지사항 0) */
  articleCount: number;
  isPinned: boolean;
  createdAt: Date;
  updatedAt: Date;
  /** 푸시를 보낸 시각 (방해 금지 시간으로 미뤄진 동안·푸시 없이 올린 공지는 없음) */
  pushedAt?: Date;
  /** 목록용 요약 (공지사항·이전 서버는 없음) */
  highlight?: AppNotificationHighlight;
}

/** 알림 종류 하나에 든 기사 묶음 (상세 화면 구역 1개) */
export interface AppNotificationArticleSection {
  alertCategory: AlertCategory;
  articles: BriefingItem[];
}

/** 알린 기사 1건의 대응 안내 요약: 브리핑의 대응 + 대응 모아보기 구역별 건수 + 첫 공식 대응 (전체는 기사 상세) */
export interface AppNotificationArticleGuide {
  articleId: string;
  /** 원문에 적힌 대응 (AI 브리핑, 없으면 빈 배열) */
  actions: string[];
  officialCount: number;
  factCount: number;
  newsCount: number;
  /** 공식 대응 첫 항목 (KISA 먼저, 없으면 없음) */
  leadOfficialItem?: ResponseGuideItem;
}

/** 아침 요약의 분야 묶음 1개 (분야 code 는 카탈로그로 이름을 찾음, 분야 없는 소식은 other) */
export interface AppNotificationDigestFieldSection {
  fieldCode: string;
  articles: BriefingItem[];
}

/** 아침 요약 본문 (#93): 담긴 소식 수, 꼭 볼 것(주요), 분야별 묶음(건수 많은 순) */
export interface AppNotificationDigest {
  articleCount: number;
  notableArticles: BriefingItem[];
  fieldSections: AppNotificationDigestFieldSection[];
}

/** 알림함 상세: 목록 한 줄 + 전체 본문 + 링크(공지사항) + 종류별 기사 묶음·기사별 대응 안내(긴급 알림) + 아침 요약(DIGEST) */
export interface AppNotificationDetail extends AppNotificationSummary {
  linkUrl?: string;
  /** 공지 이미지·버튼 (NOTICE 만, #130). 이전 서버는 없음 > 버튼은 linkUrl 로 */
  image?: NoticeImage;
  callToAction?: NoticeCallToAction;
  articleSections: AppNotificationArticleSection[];
  /** 알린 순서대로 앞 20건까지 (공지사항·이전 서버는 빈 배열) */
  articleGuides: AppNotificationArticleGuide[];
  /** DIGEST 만 있음 */
  digest?: AppNotificationDigest;
}

/** 알림함 목록 한 페이지 */
export interface AppNotificationPage {
  items: AppNotificationSummary[];
  nextCursor?: string;
}

/** 종류별 가장 최근 글 번호 (알림 종 점 표시용, 없으면 글이 없음) */
export interface LatestAppNotificationIds {
  latestAlertId?: number;
  latestNoticeId?: number;
}
