import type { ArticleEpss, ArticleSourceChange } from './article-source-change';
import type { BriefingItem } from './briefing-item';
import type { ResponseGuideSection } from './response-guide';

/** 원문에서 확인된 값 한 줄 (라벨·값 모두 서버가 준 그대로. 원문에 없으면 서버가 '원문에 없음'을 줌) */
export interface ArticleFact {
  label: string;
  value: string;
}

/** 영향을 받는 대상 한 줄: 대상 이름 + (버전 범위·조건, 원문에 있는 값만) */
export interface ArticleBriefAffectedTarget {
  target: string;
  detail?: string;
}

/** AI 브리핑 (짧은 한 가지 용도 필드 묶음): 한 줄 결론 > 무슨 일 > 왜 중요 > 영향 대상 > 대응 */
export interface ArticleBrief {
  /** 한 줄 결론 (약 60자) */
  oneLine: string;
  /** 무슨 일인지 1~2문장 */
  whatHappened?: string;
  whyItMatters?: string;
  /** 0~4개 */
  affectedTargets: ArticleBriefAffectedTarget[];
  /** 원문에 적힌 대응 0~4개 (원문에 없으면 빈 배열) */
  actions: string[];
}

/** 요약 대기 사유 (#252): 오늘 요약 상한(DAILY_LIMIT), AI 예산 소진(AI_BUDGET) */
export const SUMMARY_PENDING_REASONS = ['DAILY_LIMIT', 'AI_BUDGET'] as const;
export type SummaryPendingReason = (typeof SUMMARY_PENDING_REASONS)[number];

/** 기사 상세 (앱 안 브리프): 기사 + AI 브리핑(없으면 이전 방식 요약) + 원문에서 확인된 값 + 함께 볼 소식 + 대응 모아보기 */
export interface ArticleDetail {
  article: BriefingItem;
  /** AI 브리핑. 이전 방식 요약만 있는 기사·아직 정리 전인 기사는 없음 */
  brief?: ArticleBrief;
  /** AI 가 쓴 한국어 요약 3~5문장 (아직 없으면 없음) */
  summary?: string;
  /** 핵심 2~4개 (아직 없으면 빈 배열) */
  keyPoints: string[];
  /** 원문에 적힌 대응 (원문에 없으면 없음) */
  actionGuide?: string;
  isAiSummarized: boolean;
  /** AI 요약을 기다리는 중 (서버 isSummaryPending, 이 값을 주지 않는 이전 서버는 false: 요약 카드를 숨김) */
  isSummaryPending: boolean;
  /** 요약 대기 중 쉬는 사유 (#252, 곧 요약하거나 이전 서버면 없음) */
  summaryPendingReason?: SummaryPendingReason;
  facts: ArticleFact[];
  relatedItems: BriefingItem[];
  /** 같은 취약점을 다룬 공개 자료 (구역 순서대로, 없으면 빈 배열: 그때는 함께 볼 소식을 보여 줌) */
  responseGuideSections: ResponseGuideSection[];
  /** 원문 변경 (#153, 최근순, 없으면 빈 배열) */
  sourceChanges: ArticleSourceChange[];
  /** 원문이 바뀌어 브리핑을 다시 쓰는 중 (지금 브리핑은 바뀌기 전 원문 기준, 이전 서버는 false) */
  isBriefRefreshPending: boolean;
  /** FIRST EPSS (없으면 없음) */
  epss?: ArticleEpss;
  /** 같은 사건 보도 (#163, 대표 먼저 > 최신순, 자기 자신 제외). 묶음 없음·이전 서버면 빈 배열 */
  storyArticles: StoryArticle[];
  /** 좋아요 수 (#127, 0 이상). 이 필드가 생기기 전 서버면 없음 */
  likeCount?: number;
  /** 로그인한 계정의 반응 상태 (#240, 로그아웃·이전 서버면 없음) */
  viewer?: ArticleViewer;
}

/** 기사를 보는 계정의 반응 상태 */
export interface ArticleViewer {
  isSaved: boolean;
  isLiked: boolean;
  isFollowing: boolean;
}

/** 같은 사건 보도 1건: 기사 + 묶음 대표인지 */
export interface StoryArticle {
  article: BriefingItem;
  isLead: boolean;
}
