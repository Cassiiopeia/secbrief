import { toKoreanMonthDay } from '@/core/format/briefing-date-formatter';
import type { ArticleEpss, ArticleSourceChange } from '@/data/models/article-source-change';
import type { SbFact } from '@/design';

/**
 * 원문 변경 표시 (#153): 바뀐 내용 줄, 철회·다시 쓰는 중 안내, EPSS 확인된 정보 줄 (문구 단일 원본)
 * 값은 서버가 준 그대로, 앱은 이전 > 지금 · 날짜로 잇기만 함
 */
export const SOURCE_CHANGE_CARD_TITLE = '원문이 바뀌었어요';
export const WITHDRAWN_NOTICE = 'NVD 가 이 취약점 기록을 철회했어요. 철회 사유는 원문에서 확인해 주세요.';
export const BRIEF_REFRESH_NOTICE = '원문 설명이 바뀌어 브리핑을 다시 쓰고 있어요. 아래 브리핑은 바뀌기 전 원문 기준이에요.';
export const EPSS_FACT_LABEL = '악용 가능성 (EPSS)';
// 값 없는 변경의 문구 (사실 값 변경은 이전 > 지금 값)
const VALUELESS_CHANGE_TEXTS = {
  DESCRIPTION: '원문 설명이 바뀌었어요',
  WITHDRAWN: '원문에서 철회했어요',
  BRIEF_REWRITTEN: '바뀐 원문으로 다시 썼어요',
  KEV_LISTED: 'CISA 악용 확인 목록에 올랐어요',
} as const;
const NEW_VALUE_SUFFIX = '(새로 생겼어요)';
const VALUE_ARROW = '→';
const PART_SEPARATOR = ' · ';
const PERCENT_SCALE = 100;
// EPSS 확률 표시 소수 자리 (예: 2.9%)
const EPSS_SCORE_FRACTION_DIGITS = 1;
// "상위 N%" 최솟값 (백분위 0.999 이상도 상위 1%)
const MINIMUM_TOP_PERCENT = 1;

/** 원문 변경 > 바뀐 내용 줄 (최근순 그대로): 라벨 + "이전 → 지금 · M월 D일" (값 없는 변경은 고정 문구) */
export function toSourceChangeFacts(changes: ArticleSourceChange[]): SbFact[] {
  return changes
    .map((change) => ({ label: change.label, changeText: toChangeValueText(change), detectedAt: change.detectedAt }))
    // 이전·지금 값이 모두 없는 줄은 날짜만 남아 숨김 (빈 줄 숨김 규칙, #139)
    .filter((changeRow) => changeRow.label.trim() !== '' && changeRow.changeText.trim() !== '')
    .map((changeRow) => ({ label: changeRow.label, value: [changeRow.changeText, toKoreanMonthDay(changeRow.detectedAt)].join(PART_SEPARATOR) }));
}

/** EPSS > 확인된 정보 줄: "2.9% · 상위 13% · 11월 28일 기준" (서버 값을 백분율로 바꿔 쓰기만) */
export function toEpssFact(epss: ArticleEpss): SbFact {
  const scorePercent = (epss.score * PERCENT_SCALE).toFixed(EPSS_SCORE_FRACTION_DIGITS);
  const topPercent = Math.max(MINIMUM_TOP_PERCENT, Math.round((1 - epss.percentile) * PERCENT_SCALE));
  return {
    label: EPSS_FACT_LABEL,
    value: [`${scorePercent}%`, `상위 ${topPercent}%`, `${toDateOnlyMonthDay(epss.scoredOn)} 기준`].join(PART_SEPARATOR),
  };
}

function toChangeValueText(change: ArticleSourceChange): string {
  if (change.kind === 'DESCRIPTION' || change.kind === 'WITHDRAWN' || change.kind === 'BRIEF_REWRITTEN' || change.kind === 'KEV_LISTED') {
    return VALUELESS_CHANGE_TEXTS[change.kind];
  }
  if (change.currentValue === undefined) return change.previousValue ?? '';
  if (change.previousValue === undefined) return `${change.currentValue} ${NEW_VALUE_SUFFIX}`;
  return `${change.previousValue} ${VALUE_ARROW} ${change.currentValue}`;
}

// YYYY-MM-DD > M월 D일 (날짜만이라 시간대로 바꾸지 않음)
function toDateOnlyMonthDay(dateOnly: string): string {
  const [, month, day] = dateOnly.split('-').map(Number);
  return `${month}월 ${day}일`;
}
