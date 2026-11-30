/**
 * 보안 논문 (#193): 연구 분야, 목록 카드, 상세, 주간 트렌드
 * 초록 원문·PDF 는 서버가 내보내지 않음 (AI 한국어 요약 + 제목·저자·학회·날짜·공식 출판처 링크만)
 */

/** 연구 분야 1개 (서버 paper_topic, 보이는 분야만 순서대로) */
export interface PaperTopic {
  /** API 값 (영어 대문자) */
  code: string;
  name: string;
  displayOrder: number;
}

// 요약 상태 4개: PENDING 대기, DONE 완료, FAILED 3회 실패(제목·링크만), NO_ABSTRACT 초록 없음(제목·링크만)
export const PAPER_SUMMARY_STATUSES = ['PENDING', 'DONE', 'FAILED', 'NO_ABSTRACT'] as const;
export type PaperSummaryStatus = (typeof PAPER_SUMMARY_STATUSES)[number];

/** 논문 목록 카드 1건 */
export interface PaperCard {
  id: string;
  /** 원문 제목 */
  title: string;
  /** AI 한국어 제목 (없으면 없음) */
  translatedTitle?: string;
  /** AI 한 줄 요약 (없으면 없음) */
  oneLine?: string;
  /** 앞 3명 + "외 N명" (빈 글이면 없음) */
  authorNames?: string;
  venueName?: string;
  sourceCode: string;
  sourceName: string;
  publishedAt: Date;
  /** 게시일을 수집일로 짐작했는지 */
  isPublishedAtEstimated: boolean;
  topicCode?: string;
  /** 공식 출판처 (항상 있음: 없는 항목은 서버가 저장하지 않음) */
  landingUrl: string;
  isSummaryPending: boolean;
}

/** 논문 목록 한 페이지: 항목 + 다음 페이지 위치 (마지막이면 없음) */
export interface PaperPage {
  items: PaperCard[];
  nextCursor?: string;
}

/** 요약 핵심 3개 */
export interface PaperKeyPoints {
  problem: string;
  approach: string;
  result: string;
}

/** 논문 상세: 카드 값 + 핵심·키워드·저자 수·DOI·출판본·요약 상태 */
export interface PaperDetail extends PaperCard {
  keyPoints?: PaperKeyPoints;
  keywords: string[];
  authorCount: number;
  doi?: string;
  /** 프리프린트의 출판본 (없으면 없음) */
  publishedVersion?: { url: string; venueName?: string };
  summaryStatus: PaperSummaryStatus;
}

/** 주간 트렌드의 분야 1개 */
export interface PaperTrendTopic {
  topicCode: string;
  topicName: string;
  paperCount: number;
  previousWeekCount: number;
  changeCount: number;
  /** AI 트렌드 단락 (관리자 게시 전이면 없음) */
  trendSummary?: string;
  /** 대표 논문 최대 3편 */
  representativePapers: PaperCard[];
}

/** 주간 트렌드: 주(월~일) + 분야별(논문 많은 순) + 고를 수 있는 주(최신순). 트렌드가 하나도 없으면 날짜 없음·빈 목록 */
export interface PaperTrend {
  weekStartDate?: Date;
  /** 주 시작일 원본 (YYYY-MM-DD, 주 고르기 칩 값) */
  weekStartDateValue?: string;
  weekEndDate?: Date;
  totalPaperCount: number;
  previousWeekTotalCount: number;
  topics: PaperTrendTopic[];
  /** 서버에 다시 보낼 주 시작일 원본 (YYYY-MM-DD, 최신순) */
  availableWeekStartDates: string[];
}

/** 논문 묶음 알림 상세 (GET /api/v1/notifications/{id} 의 paperDigest) */
export interface PaperDigestNotification {
  paperCount: number;
  papers: PaperCard[];
}
