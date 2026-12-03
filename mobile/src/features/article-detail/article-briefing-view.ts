import type { ArticleBrief } from '@/data/models/article-detail';

/** AI 가 쓴 구역 맨 아래 안내 한 줄 (브리핑 카드, 이전 방식 요약 카드 공통, #257): 아이콘 없이 말로만 */
export const AI_SOURCE_CHECK_NOTE = 'AI가 원문을 읽고 정리했어요. 정확한 내용은 원문에서 확인해 주세요.';
/** 안내 줄 끝 글자 버튼 */
export const ORIGINAL_ARTICLE_LINK_LABEL = '원문 보기';
/** AI 한 줄 요약을 읽기 도우미가 읽을 때 앞에 붙이는 말 (화면에는 제목 없음) */
const AI_SUMMARY_ACCESSIBILITY_PREFIX = 'AI 요약';

// 브리핑 구역 제목 4개 (화면 문구 단일 원본). 맨 위 한 줄 요약은 제목 없이 문장만 (#257)
export const BRIEFING_SECTION_TITLES = {
  whatHappened: '무슨 일이 있었나요',
  whyItMatters: '왜 중요한가요',
  affectedTargets: '영향을 받는 대상',
  actions: '이렇게 대응해요',
} as const;

/** 영향을 받는 대상 한 줄 표시 내용 (값은 서버가 준 그대로) */
export interface AffectedTargetView {
  target: string;
  /** 버전 범위·조건 (원문에 있을 때만) */
  detail?: string;
  accessibilityLabel: string;
}

/**
 * AI 브리핑 표시 내용: 맨 위 한 줄 요약(제목 없음)은 항상, 나머지 구역 4개(무슨 일, 왜 중요, 영향 대상, 대응)는 값이 있을 때만 보임
 * 대응이 없으면 '없어요' 문구 대신 구역째 숨김 (뉴스 대부분이 같은 문구를 반복하던 것 정리, 원문은 아래 원문 보기, #139)
 */
export interface ArticleBriefingView {
  /** 카드 맨 아래 AI 안내 한 줄 */
  aiSourceNote: string;
  oneLine: string;
  /** 한 줄 요약 읽기 도우미 문구 (예: AI 요약, 요약 문장) */
  oneLineAccessibilityLabel: string;
  /** 없으면 구역을 숨김 */
  whatHappened?: string;
  /** 없으면 구역을 숨김 */
  whyItMatters?: string;
  /** 비면 구역을 숨김 */
  affectedTargets: AffectedTargetView[];
  /** 비면 구역을 숨김 */
  actions: string[];
  /** 기사의 카탈로그 제품 code (영향 대상에 알림 받기 알약, #128). 분류 전이면 없음 */
  productCode?: string;
}

/** 브리핑 > 표시 내용: 한 줄 요약 > 무슨 일 > 왜 중요 > 영향 대상 > 대응 */
export function toArticleBriefingView(brief: ArticleBrief, productCode?: string): ArticleBriefingView {
  return {
    aiSourceNote: AI_SOURCE_CHECK_NOTE,
    oneLine: brief.oneLine,
    oneLineAccessibilityLabel: `${AI_SUMMARY_ACCESSIBILITY_PREFIX}, ${brief.oneLine}`,
    whatHappened: brief.whatHappened,
    whyItMatters: brief.whyItMatters,
    affectedTargets: brief.affectedTargets.map(({ target, detail }) => ({
      target,
      detail,
      accessibilityLabel: detail === undefined ? target : `${target}, ${detail}`,
    })),
    actions: brief.actions,
    productCode,
  };
}

/** 제품 이름(정식·짧은 이름)이 들어 있는 첫 영향 대상 줄 (대소문자 무시, 없으면 -1: 목록 끝에 제품 줄을 따로) */
export function toProductTargetIndex(affectedTargets: AffectedTargetView[], productNames: string[]): number {
  const normalizedNames = productNames.map((name) => name.trim().toLowerCase()).filter((name) => name !== '');
  return affectedTargets.findIndex((affectedTarget) => normalizedNames.some((name) => affectedTarget.target.toLowerCase().includes(name)));
}
