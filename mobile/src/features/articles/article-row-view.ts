import { toCompactDateLabel } from '@/core/format/briefing-date-formatter';
import { type ArticleImportance, type BriefingItem, GENERAL_TOPIC } from '@/data/models/briefing-item';
import type { SbArticleKickerContent, SbArticleSecondaryLine, SbBadgeContent, SbCvssGaugeValue, SbHashtag, SbTopicCoverSelection } from '@/design';

import type { TagCatalogIndex } from '../catalog/tag-catalog-view';
import { toCardHashtags } from '../keywords/keyword-view-state';
import { toRelatedCoverageLabel } from '../story/story-texts';
import { toArticleBadges, toArticleStatusBadge, toCvssGaugeValue } from './article-badges';
import { toArticleImageUrl, toArticleTopicCover } from './article-cover';
import {
  toCompactMetaLabel,
  toCvssLabel,
  toDisplayTitle,
  toKindLabel,
  toMetaLabel,
  toOneLineAccessibilityLabel,
  toTopicLabel,
  toTranslatedMarkLabel,
} from './article-labels';

export * from './article-badges';
export * from './article-labels';

/** 소식 한 건의 표시 내용 (큰 카드·중간 카드·조밀한 행이 함께 씀) + 원문 주소 */
export interface ArticleRowView {
  id: string;
  title: string;
  /** 번역 항목의 원문 제목 (상세 머리) */
  originalTitle?: string;
  /** 목록 카드·행의 제목 아래 작은 줄: 한 줄 결론, 없으면 번역 항목의 원문 제목, 둘 다 없으면 없음 */
  secondaryLine?: SbArticleSecondaryLine;
  /** 게시자 · 절대 날짜 · 상대 표기 (읽기 도우미용 전체 표기) */
  metaLabel: string;
  /** 게시자 · 짧은 날짜 (머리 줄 뒤쪽, 행사 목록) */
  compactMetaLabel: string;
  /** 카드·행 제목 위 머리 줄 (#137): 상태 배지 0~1개 + 분류 · 게시자 · 짧은 날짜 */
  kicker: SbArticleKickerContent;
  /** 카드 맨 아래 작은 줄 (#163: 목록은 "관련 보도 N건", 같은 사건 구역은 "대표 보도", 없으면 줄 없음) */
  footnoteLabel?: string;
  /** 번역 항목의 번역 아이콘 읽기 도우미 문구 (번역 아니면 없음: 아이콘 없음) */
  translatedMarkLabel?: string;
  /** 배지 전체 (상세 머리, 목록은 머리 줄 상태 배지 1개만) */
  badges: SbBadgeContent[];
  /** 한 줄 행 앞 굵은 이름 (패키지 > 카탈로그 제품 > 제목 속 이름) */
  leadingName?: string;
  /** 한 줄 행 오른쪽 (생태계·분야 짧은 이름 · 짧은 날짜) */
  oneLineTrailingLabel: string;
  cvss?: SbCvssGaugeValue;
  /** 상세에 보일 해시태그 (최대 3개, 목록 카드에는 없음 #137) */
  hashtags: SbHashtag[];
  /** 대표 이미지 절대 주소 (행 썸네일·큰 카드·상세 머리 공통). 없으면 그림 없이 글로, 제목 전체 */
  imageUrl?: string;
  /** 큰 카드에서 이미지가 없을 때 그림 자리를 채울 주제 커버 (#125, 목록 행은 쓰지 않음) */
  topicCover: SbTopicCoverSelection;
  /** 표현 크기를 고르는 기준 */
  importance: ArticleImportance;
  /** 게시자 이름 (원문 보기 버튼) */
  publisherName: string;
  /** 종류 이름 (상세 화면 머리: 뉴스·공지·취약점) */
  kindLabel: string;
  publishedAt: Date;
  accessibilityLabel: string;
  originalUrl: string;
  /** 출처 코드 (경보단계 글은 기사 상세 대신 경보단계 화면으로 열기, 이전 서버면 없음) */
  sourceCode?: string;
  /** 카탈로그 제품 code (#128 제품 칩 > 제품 화면, 분류 전이면 없음) */
  productCode?: string;
}

/** 소식 > 표시 내용: 제목(번역 우선) > 원문 제목 > 제목 아래 줄 > 메타 > 머리 줄(상태 배지·분류) > 카드 아래 줄(관련 보도) > 배지 > CVSS > 해시태그 > 대표 이미지 > 큰 카드 주제 커버 */
export function toArticleRowView(item: BriefingItem, now: Date, catalogIndex?: TagCatalogIndex): ArticleRowView {
  const metaLabel = toMetaLabel(item, now);
  // 같은 사건 묶음 (#163): 카드 맨 아래 줄·읽기 도우미에 "관련 보도 N건" (머리 줄은 그대로)
  const relatedCoverageLabel = toRelatedCoverageLabel(item.story);
  const cvssLabel = toCvssLabel(item);
  const originalTitle = item.translatedTitle !== undefined ? item.title : undefined;
  return {
    id: item.id,
    title: toDisplayTitle(item),
    originalTitle,
    secondaryLine: toArticleSecondaryLine(item.oneLine, originalTitle),
    metaLabel,
    compactMetaLabel: toCompactMetaLabel(item, now),
    kicker: {
      statusBadge: toArticleStatusBadge(item, catalogIndex?.findTag('PRODUCT', item.productCode), now),
      label: toKickerLabel(toArticleCategoryLabel(item, catalogIndex), toCompactMetaLabel(item, now)),
    },
    footnoteLabel: relatedCoverageLabel,
    translatedMarkLabel: toTranslatedMarkLabel(item),
    badges: toArticleBadges(item, now),
    leadingName: item.packageName ?? (catalogIndex?.findTag('PRODUCT', item.productCode)?.shortName ?? item.subjectName),
    oneLineTrailingLabel: [
      catalogIndex?.findTag('ECOSYSTEM', item.ecosystemCode)?.shortName ?? catalogIndex?.findTag('FIELD', item.fieldCode)?.shortName,
      toCompactDateLabel(item.publishedAt, now),
    ]
      .filter((part) => part !== undefined)
      .join(' · '),
    cvss: toCvssGaugeValue(item),
    hashtags: toCardHashtags(item.keywords),
    imageUrl: toArticleImageUrl(item),
    topicCover: toArticleTopicCover(item),
    importance: item.importance,
    publisherName: item.publisherName,
    kindLabel: toKindLabel(item.kind),
    publishedAt: item.publishedAt,
    accessibilityLabel: [
      toDisplayTitle(item),
      toTranslatedMarkLabel(item),
      toOneLineAccessibilityLabel(item),
      metaLabel,
      relatedCoverageLabel,
      cvssLabel,
      '자세히 보기',
    ]
      .filter((part) => part !== undefined)
      .join(', '),
    originalUrl: item.originalUrl,
    sourceCode: item.sourceCode,
    productCode: item.productCode,
  };
}

/** 제목 아래 줄 고르기: 한 줄 결론(AI) 우선 > 번역 항목의 원문 제목 > 없음 */
export function toArticleSecondaryLine(oneLine: string | undefined, originalTitle: string | undefined): SbArticleSecondaryLine | undefined {
  if (oneLine !== undefined) return { text: oneLine, tone: 'summary' };
  if (originalTitle !== undefined) return { text: originalTitle, tone: 'reference' };
  return undefined;
}

// 머리 줄 조각 구분
const KICKER_SEPARATOR = ' · ';

/**
 * 소식 > 분류 이름 1개 (머리 줄 맨 앞, #137): 생태계 > 분야 > 주제(일반 제외) > 회사·제품 > 없음
 * 주체·분야·해시태그가 같은 대상을 세 번 말하지 않게 하나만 고름. 카탈로그 제품이면 회사·제품은 제품 칩 몫이라 뺌
 */
export function toArticleCategoryLabel(item: BriefingItem, catalogIndex?: TagCatalogIndex): string | undefined {
  const ecosystemName = catalogIndex?.findTag('ECOSYSTEM', item.ecosystemCode)?.shortName;
  const fieldName = catalogIndex?.findTag('FIELD', item.fieldCode)?.shortName;
  const topicName = item.topic === GENERAL_TOPIC ? undefined : toTopicLabel(item.topic);
  const isCatalogProduct = catalogIndex?.findTag('PRODUCT', item.productCode) !== undefined;
  return ecosystemName ?? fieldName ?? topicName ?? (isCatalogProduct ? undefined : item.subjectName);
}

/** 분류 + 게시자 · 짧은 날짜 > 머리 줄 글 (분류가 없으면 게시자부터) */
function toKickerLabel(categoryLabel: string | undefined, dateMetaLabel: string): string {
  return categoryLabel === undefined ? dateMetaLabel : `${categoryLabel}${KICKER_SEPARATOR}${dateMetaLabel}`;
}
