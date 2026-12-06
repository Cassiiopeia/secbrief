import { toSbTopicCoverVariantIndex } from './sb-topic-cover-variant';

/**
 * 주제 커버 그림 15종 x 3장 (이미지 없는 큰 카드의 그림 자리, #125): vulnerability 취약점, ransomware 랜섬웨어, privacy 개인정보,
 * remoteAccess 원격 접속, database 데이터베이스, supplyChain 공급망, policy 정책·규제, event 행사, general 그 밖,
 * breach 침해 사고, malware 악성코드, aiSecurity AI 보안, cybercrime 사이버 범죄, identity 계정·인증, cryptography 암호 기술 (#318)
 */
export type SbTopicCoverKind =
  | 'vulnerability'
  | 'ransomware'
  | 'privacy'
  | 'remoteAccess'
  | 'database'
  | 'supplyChain'
  | 'policy'
  | 'event'
  | 'general'
  | 'breach'
  | 'malware'
  | 'aiSecurity'
  | 'cybercrime'
  | 'identity'
  | 'cryptography';

/** 주제 커버 고르기: 주제 + 같은 기사면 늘 같은 그림을 고르는 값 (기사 id) */
export interface SbTopicCoverSelection {
  kind: SbTopicCoverKind;
  variantSeed: string;
}

// 그림 파일 단일 원본 (require 는 번들 자산 번호): assets/topic-covers (투명 WebP 960x480 = 2:1, 밝은·어두운 판 공용)
export const SB_TOPIC_COVER_SOURCES: Record<SbTopicCoverKind, readonly number[]> = {
  vulnerability: [
    require('@/assets/topic-covers/cover-vulnerability-1.webp'),
    require('@/assets/topic-covers/cover-vulnerability-2.webp'),
    require('@/assets/topic-covers/cover-vulnerability-3.webp'),
  ],
  ransomware: [
    require('@/assets/topic-covers/cover-ransomware-1.webp'),
    require('@/assets/topic-covers/cover-ransomware-2.webp'),
    require('@/assets/topic-covers/cover-ransomware-3.webp'),
  ],
  privacy: [
    require('@/assets/topic-covers/cover-privacy-1.webp'),
    require('@/assets/topic-covers/cover-privacy-2.webp'),
    require('@/assets/topic-covers/cover-privacy-3.webp'),
  ],
  remoteAccess: [
    require('@/assets/topic-covers/cover-remote-access-1.webp'),
    require('@/assets/topic-covers/cover-remote-access-2.webp'),
    require('@/assets/topic-covers/cover-remote-access-3.webp'),
  ],
  database: [
    require('@/assets/topic-covers/cover-database-1.webp'),
    require('@/assets/topic-covers/cover-database-2.webp'),
    require('@/assets/topic-covers/cover-database-3.webp'),
  ],
  supplyChain: [
    require('@/assets/topic-covers/cover-supply-chain-1.webp'),
    require('@/assets/topic-covers/cover-supply-chain-2.webp'),
    require('@/assets/topic-covers/cover-supply-chain-3.webp'),
  ],
  policy: [
    require('@/assets/topic-covers/cover-policy-1.webp'),
    require('@/assets/topic-covers/cover-policy-2.webp'),
    require('@/assets/topic-covers/cover-policy-3.webp'),
  ],
  event: [
    require('@/assets/topic-covers/cover-event-1.webp'),
    require('@/assets/topic-covers/cover-event-2.webp'),
    require('@/assets/topic-covers/cover-event-3.webp'),
  ],
  general: [
    require('@/assets/topic-covers/cover-general-1.webp'),
    require('@/assets/topic-covers/cover-general-2.webp'),
    require('@/assets/topic-covers/cover-general-3.webp'),
  ],
  breach: [
    require('@/assets/topic-covers/cover-breach-1.webp'),
    require('@/assets/topic-covers/cover-breach-2.webp'),
    require('@/assets/topic-covers/cover-breach-3.webp'),
  ],
  malware: [
    require('@/assets/topic-covers/cover-malware-1.webp'),
    require('@/assets/topic-covers/cover-malware-2.webp'),
    require('@/assets/topic-covers/cover-malware-3.webp'),
  ],
  aiSecurity: [
    require('@/assets/topic-covers/cover-ai-security-1.webp'),
    require('@/assets/topic-covers/cover-ai-security-2.webp'),
    require('@/assets/topic-covers/cover-ai-security-3.webp'),
  ],
  cybercrime: [
    require('@/assets/topic-covers/cover-cybercrime-1.webp'),
    require('@/assets/topic-covers/cover-cybercrime-2.webp'),
    require('@/assets/topic-covers/cover-cybercrime-3.webp'),
  ],
  identity: [
    require('@/assets/topic-covers/cover-identity-1.webp'),
    require('@/assets/topic-covers/cover-identity-2.webp'),
    require('@/assets/topic-covers/cover-identity-3.webp'),
  ],
  cryptography: [
    require('@/assets/topic-covers/cover-cryptography-1.webp'),
    require('@/assets/topic-covers/cover-cryptography-2.webp'),
    require('@/assets/topic-covers/cover-cryptography-3.webp'),
  ],
};

/** 주제 커버 고르기 > 그림 자산 */
export function toSbTopicCoverSource({ kind, variantSeed }: SbTopicCoverSelection): number {
  const sources = SB_TOPIC_COVER_SOURCES[kind];
  return sources[toSbTopicCoverVariantIndex(variantSeed, sources.length)];
}
