import { ARTICLE_SOURCE_CHANGE_KINDS, type ArticleEpss, type ArticleSourceChange } from '../models/article-source-change';
import { isObject, toNonBlankText } from './unknown-value-guards';

// 서버 LocalDate 모양 (예: 2026-11-28)
const DATE_ONLY_PATTERN = /^\d{4}-\d{2}-\d{2}$/;

/**
 * 서버 원문 변경·EPSS 응답 > 앱 값 (#153, 모든 칸을 믿지 않고 읽음: 이 필드가 생기기 전 서버는 아예 안 줌)
 * 모르는 종류·라벨 없음·날짜가 깨진 항목은 버림
 */
export function toArticleSourceChanges(value: unknown): ArticleSourceChange[] {
  if (!Array.isArray(value)) return [];
  return value.flatMap((changeValue): ArticleSourceChange[] => {
    if (!isObject(changeValue)) return [];
    const kind = ARTICLE_SOURCE_CHANGE_KINDS.find((knownKind) => knownKind === changeValue.kind);
    const label = toNonBlankText(changeValue.label);
    const detectedAt = toValidDate(changeValue.detectedAt);
    if (kind === undefined || label === undefined || detectedAt === undefined) return [];
    return [
      {
        kind,
        label,
        previousValue: toNonBlankText(changeValue.previousValue),
        currentValue: toNonBlankText(changeValue.currentValue),
        detectedAt,
      },
    ];
  });
}

/** 서버 EPSS > 앱 값 (점수·백분위가 0~1 숫자가 아니거나 기준일·출처 링크가 없으면 없음) */
export function toArticleEpss(value: unknown): ArticleEpss | undefined {
  if (!isObject(value)) return undefined;
  const scoredOn = typeof value.scoredOn === 'string' && DATE_ONLY_PATTERN.test(value.scoredOn) ? value.scoredOn : undefined;
  const sourceUrl = toNonBlankText(value.sourceUrl);
  if (!isProbability(value.score) || !isProbability(value.percentile) || scoredOn === undefined || sourceUrl === undefined) {
    return undefined;
  }
  return { score: value.score, percentile: value.percentile, scoredOn, sourceUrl };
}

function isProbability(value: unknown): value is number {
  return typeof value === 'number' && value >= 0 && value <= 1;
}

function toValidDate(value: unknown): Date | undefined {
  if (typeof value !== 'string') return undefined;
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? undefined : date;
}
