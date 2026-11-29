import { toApiTopic, toBriefingTopic } from '@/data/mappers/api-response-mapper';
import { type BriefingTopic, GENERAL_TOPIC } from '@/data/models/briefing-item';
import type { CatalogTag } from '@/data/models/catalog-tag';

/**
 * 주제 이름·목록 조회 (#144): 서버 카탈로그 TOPIC 이 단일 원본, 카탈로그 색인을 만들 때마다 여기를 채움 (useTagCatalogIndex)
 * 목록 행처럼 색인을 받지 않는 곳도 같은 값을 쓰게 함. 아직 못 받았으면 이름·목록 없음 (그 배지·칩은 그리지 않음)
 */
let topicTagByCode = new Map<string, CatalogTag>();
let orderedTopicTags: CatalogTag[] = [];

/** 카탈로그 주제 반영 (순서 그대로) */
export function replaceTopicCatalog(topicTags: CatalogTag[]): void {
  orderedTopicTags = topicTags;
  topicTagByCode = new Map(topicTags.map((tag) => [tag.code, tag]));
}

/** 주제 > 짧은 이름 (카탈로그에 없으면 없음) */
export function toTopicLabel(topic: BriefingTopic): string | undefined {
  return topicTagByCode.get(toApiTopic(topic))?.shortName;
}

/** 모아 볼 수 있는 주제: 카탈로그 순서, 일반 제외 */
export function toBrowsableTopics(): BriefingTopic[] {
  return orderedTopicTags.map((tag) => toBriefingTopic(tag.code)).filter((topic) => topic !== GENERAL_TOPIC);
}

export function isBrowsableTopic(topic: BriefingTopic): boolean {
  return topic !== GENERAL_TOPIC && topicTagByCode.has(toApiTopic(topic));
}
