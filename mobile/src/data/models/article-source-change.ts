/**
 * 원문 변경 (#153): 서버 ArticleChangeKind 와 같은 값 10개 (선언 순서 같음, server-contract 테스트가 확인)
 * 사실 값 6개(CVSS 점수·버전·벡터, 심각도, CWE, 영향 제품)는 이전 > 지금 값, 나머지 4개(원문 설명, 철회, 브리핑 다시 씀, 악용 확인 등재)는 값 없음
 */
export const ARTICLE_SOURCE_CHANGE_KINDS = [
  'CVSS_SCORE',
  'CVSS_VERSION',
  'CVSS_VECTOR',
  'SEVERITY',
  'WEAKNESS',
  'AFFECTED_PRODUCT',
  'DESCRIPTION',
  'WITHDRAWN',
  'BRIEF_REWRITTEN',
  'KEV_LISTED',
] as const;

export type ArticleSourceChangeKind = (typeof ARTICLE_SOURCE_CHANGE_KINDS)[number];

/** 원문 변경 1건 (라벨·값은 서버가 준 그대로, 앱에서 만들지 않음) */
export interface ArticleSourceChange {
  kind: ArticleSourceChangeKind;
  /** 서버 라벨 (예: CVSS 점수, 원문 설명) */
  label: string;
  /** 바뀌기 전 값 (없던 값이면 없음) */
  previousValue?: string;
  currentValue?: string;
  detectedAt: Date;
}

/** FIRST EPSS (서버가 준 원문 값): 30일 안 악용 확률 0~1, 백분위 0~1, 기준일 */
export interface ArticleEpss {
  score: number;
  percentile: number;
  /** 기준일 YYYY-MM-DD (날짜만이라 시간대로 바꾸지 않음) */
  scoredOn: string;
  sourceUrl: string;
}
