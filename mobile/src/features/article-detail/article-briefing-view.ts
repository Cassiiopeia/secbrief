import type { ArticleBrief } from '@/data/models/article-detail';

/** AI 가 쓴 구역에 한 번 붙이는 표시 (브리핑 카드, 이전 방식 요약 카드 공통) */
export const AI_SUMMARY_NOTICE_LABEL = 'AI 가 요약했어요';

// 브리핑 구역 제목 5개 (화면 문구 단일 원본)
export const BRIEFING_SECTION_TITLES = {
  oneLine: '한 줄 결론',
  whatHappened: '무슨 일이에요',
  whyItMatters: '왜 중요해요',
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
 * AI 브리핑 표시 내용: 구역 5개 중 한 줄 결론은 항상, 나머지 4개(무슨 일, 왜 중요, 영향 대상, 대응)는 값이 있을 때만 보임
 * 대응이 없으면 '없어요' 문구 대신 구역째 숨김 (뉴스 대부분이 같은 문구를 반복하던 것 정리, 원문은 아래 원문 보기, #139)
 */
export interface ArticleBriefingView {
  aiNoticeLabel: string;
  oneLine: string;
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

/** 브리핑 > 표시 내용: 한 줄 결론 > 무슨 일 > 왜 중요 > 영향 대상 > 대응 */
export function toArticleBriefingView(brief: ArticleBrief, productCode?: string): ArticleBriefingView {
  return {
    aiNoticeLabel: AI_SUMMARY_NOTICE_LABEL,
    oneLine: brief.oneLine,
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
