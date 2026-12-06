import { toApiAbsoluteUrl } from '@/core/config/api-config';
import type { BriefingItem, BriefingTopic } from '@/data/models/briefing-item';
import type { SbCoverKind, SbTopicCoverKind, SbTopicCoverSelection } from '@/design';

// 소식 주제 > 대표 커버 그림 (주제 바로가기, 통계 타일 전용. 기사 그림 대신 쓰지 않음)
// 앱 자산 대응이라 그림이 있는 주제만, 그림 없는 새 주제는 일반 그림 (주제 목록·이름은 서버 카탈로그, #144)
const COVER_KIND_BY_TOPIC: Partial<Record<BriefingTopic, SbCoverKind>> = {
  vulnerability: 'target',
  ransomware: 'lock',
  privacy: 'fingerprint',
  remoteAccess: 'terminal',
  database: 'cylinder',
  supplyChain: 'network',
  policy: 'shield',
  event: 'calendar',
  general: 'signal',
  breach: 'brokenWall',
  malware: 'spikeBall',
  aiSecurity: 'sparkle',
  cybercrime: 'hook',
  identity: 'avatar',
  cryptography: 'dial',
};

// 그림이 없는 주제의 그림 (일반)
const GENERAL_COVER_KIND: SbCoverKind = 'signal';
const GENERAL_TOPIC_COVER_KIND: SbTopicCoverKind = 'general';

/** 소식 주제 > 대표 커버 그림 (주제 바로가기, 통계 타일) */
export function toTopicCoverKind(topic: BriefingTopic): SbCoverKind {
  return COVER_KIND_BY_TOPIC[topic] ?? GENERAL_COVER_KIND;
}

// 소식 주제 > 큰 카드 주제 커버 그림 (#125, 이미지 없는 큰 카드의 그림 자리. 목록 행은 쓰지 않음)
const TOPIC_COVER_KIND_BY_TOPIC: Partial<Record<BriefingTopic, SbTopicCoverKind>> = {
  vulnerability: 'vulnerability',
  ransomware: 'ransomware',
  privacy: 'privacy',
  remoteAccess: 'remoteAccess',
  database: 'database',
  supplyChain: 'supplyChain',
  policy: 'policy',
  event: 'event',
  general: 'general',
  breach: 'breach',
  malware: 'malware',
  aiSecurity: 'aiSecurity',
  cybercrime: 'cybercrime',
  identity: 'identity',
  cryptography: 'cryptography',
};

/** 소식 > 큰 카드 주제 커버 (주제 그림 + 기사 id 로 고른 장, 같은 기사면 늘 같은 그림) */
export function toArticleTopicCover(item: Pick<BriefingItem, 'id' | 'topic'>): SbTopicCoverSelection {
  return { kind: TOPIC_COVER_KIND_BY_TOPIC[item.topic] ?? GENERAL_TOPIC_COVER_KIND, variantSeed: item.id };
}

/** 소식 > 대표 이미지 절대 주소 (서버가 이미지 경로를 안 줬으면 없음: 그림 자리 없이 글로) */
export function toArticleImageUrl(item: BriefingItem): string | undefined {
  return item.imagePath === undefined ? undefined : toApiAbsoluteUrl(item.imagePath);
}
