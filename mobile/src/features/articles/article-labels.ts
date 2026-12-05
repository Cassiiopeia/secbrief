import { toArticleDateLabel, toCompactDateLabel } from '@/core/format/briefing-date-formatter';
import type { ArticleKind, ArticleRegion, BriefingItem } from '@/data/models/briefing-item';

// 주제 이름은 서버 카탈로그 (#144)
export { toTopicLabel } from '../catalog/topic-catalog';

/** 번역 제목의 읽기 도우미 문구 (목록·홈·상세 공통, 화면에는 아이콘 없음 #257) */
export const AI_TRANSLATED_TITLE_ACCESSIBILITY_LABEL = 'AI가 번역한 제목이에요';

// 추정 게시일 앞에 붙는 말 (출처가 게시일을 안 줘서 수집 시각을 씀)
const ESTIMATED_DATE_PREFIX = '수집 ';

const REGION_LABEL_BY_REGION: Record<ArticleRegion, string> = { domestic: '국내', overseas: '해외' };
const KIND_LABEL_BY_KIND: Record<ArticleKind, string> = { news: '뉴스', advisory: '공지', vulnerability: '취약점' };

export function toRegionLabel(region: ArticleRegion): string {
  return REGION_LABEL_BY_REGION[region];
}

export function toKindLabel(kind: ArticleKind): string {
  return KIND_LABEL_BY_KIND[kind];
}

/** 크게 보일 제목: 한국어 제목 우선 */
export function toDisplayTitle(item: BriefingItem): string {
  return item.translatedTitle ?? item.title;
}

/** 게시자 · (수집) 절대 날짜 · 상대 표기 (읽기 도우미, 상세 머리) */
export function toMetaLabel(item: BriefingItem, now: Date): string {
  return `${item.publisherName} · ${toEstimatedPrefix(item)}${toArticleDateLabel(item.publishedAt, now)}`;
}

/** AI 한 줄 요약을 읽기 도우미가 읽을 때 앞에 붙이는 말 (화면에는 표시 없음, #257) */
const AI_SUMMARY_ACCESSIBILITY_PREFIX = 'AI 요약';

/** AI 한 줄 요약의 읽기 도우미 문구 (예: AI 요약, 요약 문장), 요약이 없으면 없음 */
export function toOneLineAccessibilityLabel(item: BriefingItem): string | undefined {
  return item.oneLine === undefined ? undefined : `${AI_SUMMARY_ACCESSIBILITY_PREFIX}, ${item.oneLine}`;
}

/** 번역 항목이면 'AI가 번역한 제목이에요', 아니면 없음 (읽기 도우미 전용) */
export function toTranslatedTitleAccessibilityLabel(item: BriefingItem): string | undefined {
  return item.translatedTitle !== undefined ? AI_TRANSLATED_TITLE_ACCESSIBILITY_LABEL : undefined;
}

/** 상세 머리 원문 제목 줄의 읽기 도우미 문구 (예: AI가 번역한 제목이에요. 원문 제목, Example) */
export function toOriginalTitleAccessibilityLabel(originalTitle: string): string {
  return `${AI_TRANSLATED_TITLE_ACCESSIBILITY_LABEL}. 원문 제목, ${originalTitle}`;
}

/** 게시자 · (수집) 짧은 날짜 (카드·행·스트림에 보이는 줄) */
export function toCompactMetaLabel(item: BriefingItem, now: Date): string {
  return `${item.publisherName} · ${toEstimatedPrefix(item)}${toCompactDateLabel(item.publishedAt, now)}`;
}

function toEstimatedPrefix(item: BriefingItem): string {
  return item.isPublishedAtEstimated ? ESTIMATED_DATE_PREFIX : '';
}

/** CVSS 표기 (예: CVSS 9.8 (v3.1)), 점수 없으면 없음 */
export function toCvssLabel(item: BriefingItem): string | undefined {
  if (item.cvssScore === undefined) return undefined;
  const versionSuffix = item.cvssVersion ? ` (v${item.cvssVersion})` : '';
  return `CVSS ${item.cvssScore.toFixed(1)}${versionSuffix}`;
}
