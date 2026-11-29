import { type BriefingItem, GENERAL_TOPIC } from '@/data/models/briefing-item';
import type { CatalogTag } from '@/data/models/catalog-tag';
import type { SbBadgeContent, SbCvssGaugeValue, SbSeverityTone } from '@/design';

import { toKindLabel, toTopicLabel } from './article-labels';

const URGENT_BADGE_LABEL = '긴급';
// 원문 변경 (#153): 서버가 변경을 반영한 지 7일 안이면 업데이트, 철회되면 철회됨
const SOURCE_UPDATED_BADGE_LABEL = '업데이트';
const WITHDRAWN_BADGE_LABEL = '철회됨';
const SOURCE_UPDATED_BADGE_DURATION_MILLISECONDS = 7 * 24 * 60 * 60 * 1000;
// CISA KEV 등재 = 실제 공격에 쓰이는 취약점 (대응 모아보기 행도 같은 말)
export const EXPLOITED_BADGE_LABEL = '악용 중';
// CVSS 심각도 구간 하한 (SbColors 심각도 4단계와 같은 기준), 만점
const CVSS_CRITICAL_MINIMUM_SCORE = 9;
const CVSS_HIGH_MINIMUM_SCORE = 7;
const CVSS_MEDIUM_MINIMUM_SCORE = 4;
const CVSS_MAXIMUM_SCORE = 10;
const CVSS_CAPTION = 'CVSS';
// 널리 쓰는 제품의 주요 소식 (카탈로그 isWidelyUsed, 서버 주요 판정 이유와 같은 말)
const WIDELY_USED_BADGE_LABEL = '널리 씀';

/** CVSS 점수 > 심각도 색조: 9.0 이상 critical, 7.0 이상 high, 4.0 이상 medium, 그 미만 low */
export function toCvssSeverityTone(cvssScore: number): SbSeverityTone {
  if (cvssScore >= CVSS_CRITICAL_MINIMUM_SCORE) return 'critical';
  if (cvssScore >= CVSS_HIGH_MINIMUM_SCORE) return 'high';
  if (cvssScore >= CVSS_MEDIUM_MINIMUM_SCORE) return 'medium';
  return 'low';
}

/** 소식 > CVSS 게이지 값: 점수(원문 값 그대로) + 버전 표기 + 10점 대비 비율 + 심각도 색조. 점수 없으면 없음 */
export function toCvssGaugeValue(item: BriefingItem): SbCvssGaugeValue | undefined {
  if (item.cvssScore === undefined) return undefined;
  return {
    scoreLabel: item.cvssScore.toFixed(1),
    caption: item.cvssVersion ? `${CVSS_CAPTION} ${item.cvssVersion}` : CVSS_CAPTION,
    ratio: Math.min(Math.max(item.cvssScore / CVSS_MAXIMUM_SCORE, 0), 1),
    tone: toCvssSeverityTone(item.cvssScore),
  };
}

/**
 * 소식 > 배지 전체 (강한 것부터): 철회됨 > 긴급 > 악용 중(KEV) > 업데이트(원문 변경 7일 안) > 회사·제품 > 주제(일반 제외) > 종류(주제와 이름이 같으면 생략)
 * CVSS 는 게이지로, AI 번역은 번역 아이콘으로 따로 보여 줌. 철회된 소식은 긴급·업데이트를 보이지 않음
 */
export function toArticleBadges(item: BriefingItem, now: Date): SbBadgeContent[] {
  const badges: SbBadgeContent[] = [];
  const topicLabel = item.topic === GENERAL_TOPIC ? undefined : toTopicLabel(item.topic);
  const kindLabel = toKindLabel(item.kind);
  const isWithdrawn = item.isWithdrawn === true;
  if (isWithdrawn) badges.push({ label: WITHDRAWN_BADGE_LABEL, tone: 'neutral' });
  if (item.isUrgent && !isWithdrawn) badges.push({ label: URGENT_BADGE_LABEL, tone: 'urgent' });
  if (item.isKev) badges.push({ label: EXPLOITED_BADGE_LABEL, tone: 'exploited' });
  if (!isWithdrawn && isRecentlySourceUpdated(item, now)) badges.push({ label: SOURCE_UPDATED_BADGE_LABEL, tone: 'notice' });
  if (item.subjectName !== undefined) badges.push({ label: item.subjectName, tone: 'subject' });
  if (topicLabel !== undefined) badges.push({ label: topicLabel, tone: 'neutral' });
  if (kindLabel !== topicLabel) badges.push({ label: kindLabel, tone: 'neutral' });
  return badges;
}

/** 원문 변경을 반영한 지 7일 안인지 */
function isRecentlySourceUpdated(item: BriefingItem, now: Date): boolean {
  if (item.sourceChangedAt === undefined) return false;
  return now.getTime() - item.sourceChangedAt.getTime() <= SOURCE_UPDATED_BADGE_DURATION_MILLISECONDS;
}

/** 배지 > 자리만 봐도 아는 분류 이름을 뺀 배지 (예: 취약점 탭의 '취약점', 상세 머리의 종류) */
export function toBadgesWithoutImplied(badges: SbBadgeContent[], impliedLabel: string | undefined): SbBadgeContent[] {
  return badges.filter((badge) => badge.tone !== 'neutral' || badge.label !== impliedLabel);
}

/**
 * 목록 카드 상태 배지 (1개까지, 강한 것부터, #137·#153): 철회됨 > 악용 중(KEV) > 긴급 > 널리 씀(주요 + 널리 쓰는 제품) > 업데이트(원문 변경 7일 안) > 없음
 * 긴급은 옆 CVSS 게이지가 이미 위험(9.0 이상)을 말하면 생략 (같은 뜻 두 번), AI 중요는 목록 기본이 주요만이라 쓰지 않음
 * 철회됨은 다른 상태를 모두 무르므로 맨 앞, 업데이트는 위험 신호보다 약해 다른 상태가 없을 때만 (머리 줄 한 줄 유지)
 */
export function toArticleStatusBadge(item: BriefingItem, product: CatalogTag | undefined, now: Date): SbBadgeContent | undefined {
  if (item.isWithdrawn === true) return { label: WITHDRAWN_BADGE_LABEL, tone: 'neutral' };
  if (item.isKev) return { label: EXPLOITED_BADGE_LABEL, tone: 'exploited' };
  const isCriticalGaugeShown = item.cvssScore !== undefined && toCvssSeverityTone(item.cvssScore) === 'critical';
  if (item.isUrgent && !isCriticalGaugeShown) return { label: URGENT_BADGE_LABEL, tone: 'urgent' };
  if (item.isNotable && product?.isWidelyUsed === true) return { label: WIDELY_USED_BADGE_LABEL, tone: 'notice' };
  if (isRecentlySourceUpdated(item, now)) return { label: SOURCE_UPDATED_BADGE_LABEL, tone: 'notice' };
  return undefined;
}
