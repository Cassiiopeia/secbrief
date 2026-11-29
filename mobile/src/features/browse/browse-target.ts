import type { Href } from 'expo-router';

import type { InterestTag, InterestTagKind } from '@/data/models/alert-interest';
import type { ArticleFilter, BriefingTopic } from '@/data/models/briefing-item';

import { toTopicLabel } from '../articles/article-labels';
import { toSourceLabel } from '../articles/source-labels';
import type { TagCatalogIndex } from '../catalog/tag-catalog-view';

/**
 * 모아 보기 화면이 보여 줄 묶음: 제목 + 소식 필터 (+ 알림 받기를 붙일 관심 기술)
 * 묶음 키 8종: topic-<주제>, source-<출처 코드>, keyword-<키워드>, kisa-all (KISA 전체), urgent (긴급 소식),
 * field-<분야 code>, ecosystem-<생태계 code>, product-<제품 code> (#128, 이름은 카탈로그)
 */
export interface BrowseTarget {
  title: string;
  filter: ArticleFilter;
  /** 분야·생태계·제품 묶음이면 그 관심 기술 (머리 알림 받기 알약, 빈 상태 알림 받기) */
  interestTag?: InterestTag;
}

const TOPIC_KEY_PREFIX = 'topic-';
const SOURCE_KEY_PREFIX = 'source-';
const KEYWORD_KEY_PREFIX = 'keyword-';
// 관심 기술 묶음 키 앞머리 (#128): 종류마다 하나
const INTEREST_TAG_KEY_PREFIXES: Record<InterestTagKind, string> = { FIELD: 'field-', ECOSYSTEM: 'ecosystem-', PRODUCT: 'product-' };
export const KISA_ALL_BROWSE_KEY = 'kisa-all';
const KISA_ALL_TITLE = 'KISA 소식';
export const URGENT_BROWSE_KEY = 'urgent';
const URGENT_TITLE = '긴급 소식';
const HASH_SIGN = '#';

// 모아 볼 수 있는 주제 8종 (일반 제외), 바로가기 표시 순서
export const BROWSABLE_TOPICS: BriefingTopic[] = [
  'vulnerability',
  'ransomware',
  'privacy',
  'remoteAccess',
  'database',
  'supplyChain',
  'policy',
  'event',
];

export const toTopicBrowseKey = (topic: BriefingTopic): string => `${TOPIC_KEY_PREFIX}${topic}`;
export const toSourceBrowseKey = (sourceCode: string): string => `${SOURCE_KEY_PREFIX}${sourceCode}`;
export const toKeywordBrowseKey = (keyword: string): string => `${KEYWORD_KEY_PREFIX}${keyword}`;
export const toInterestTagBrowseKey = (tag: InterestTag): string => `${INTEREST_TAG_KEY_PREFIXES[tag.kind]}${tag.code}`;

/** 묶음 키 > 화면 경로 (app/browse/[browseKey].tsx). 한글 키워드가 들어가므로 인코딩 */
export function toBrowseHref(browseKey: string): Href {
  return `/browse/${encodeURIComponent(browseKey)}`;
}

/**
 * 묶음 키 > 제목과 필터. 모르는 키(없는 주제, 모르는 출처, 빈 키워드·code)는 없음
 * 관심 기술 묶음 이름은 카탈로그 (아직 못 받았으면 빈 제목, 받은 뒤 그림)
 */
export function toBrowseTarget(browseKey: string, catalogIndex?: TagCatalogIndex): BrowseTarget | undefined {
  const interestTag = toInterestTagOfBrowseKey(browseKey);
  if (interestTag !== undefined) {
    return {
      title: catalogIndex?.findTag(interestTag.kind, interestTag.code)?.name ?? '',
      filter: toInterestTagFilter(interestTag),
      interestTag,
    };
  }
  if (browseKey === KISA_ALL_BROWSE_KEY) {
    return { title: KISA_ALL_TITLE, filter: { kind: 'advisory', region: 'domestic' } };
  }
  if (browseKey === URGENT_BROWSE_KEY) return { title: URGENT_TITLE, filter: { isUrgent: true } };
  if (browseKey.startsWith(TOPIC_KEY_PREFIX)) {
    const topic = BROWSABLE_TOPICS.find((candidate) => candidate === browseKey.slice(TOPIC_KEY_PREFIX.length));
    return topic === undefined ? undefined : { title: toTopicLabel(topic), filter: { topic } };
  }
  if (browseKey.startsWith(SOURCE_KEY_PREFIX)) {
    const sourceCode = browseKey.slice(SOURCE_KEY_PREFIX.length);
    const sourceLabel = toSourceLabel(sourceCode);
    return sourceLabel === undefined ? undefined : { title: sourceLabel, filter: { sourceCode } };
  }
  if (browseKey.startsWith(KEYWORD_KEY_PREFIX)) {
    const keyword = browseKey.slice(KEYWORD_KEY_PREFIX.length).trim();
    return keyword === '' ? undefined : { title: `${HASH_SIGN}${keyword}`, filter: { keyword } };
  }
  return undefined;
}

/** 묶음 키 > 관심 기술 (분야·생태계·제품 묶음이 아니거나 code 가 비면 없음) */
function toInterestTagOfBrowseKey(browseKey: string): InterestTag | undefined {
  for (const [kind, prefix] of Object.entries(INTEREST_TAG_KEY_PREFIXES) as [InterestTagKind, string][]) {
    if (!browseKey.startsWith(prefix)) continue;
    const code = browseKey.slice(prefix.length).trim();
    return code === '' ? undefined : { kind, code };
  }
  return undefined;
}

/** 관심 기술 > 목록 조건: 분야·생태계는 그 태그, 제품은 모든 출처의 그 제품 소식 (서버 관심 기술 조건) */
function toInterestTagFilter(tag: InterestTag): ArticleFilter {
  switch (tag.kind) {
    case 'FIELD':
      return { fieldCode: tag.code };
    case 'ECOSYSTEM':
      return { ecosystemCode: tag.code };
    case 'PRODUCT':
      return { interestCodes: { productCodes: [tag.code], fieldCodes: [], ecosystemCodes: [] } };
  }
}
