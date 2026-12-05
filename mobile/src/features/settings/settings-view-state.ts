import { toDateTimeLabel } from '@/core/format/briefing-date-formatter';
import type { CollectSourceStatus } from '@/data/models/collect-source-status';

import { toKindLabel, toRegionLabel } from '../articles/article-row-view';

/** 출처 행 표시 내용 */
export interface SourceStatusRowView {
  code: string;
  title: string;
  detail: string;
}

/** 출처 상태 > 행: 지역 · 종류 · 마지막 갱신 (아직 못 모음 / 마지막 시도 실패 안내) */
export function toSourceStatusRowView(status: CollectSourceStatus, now: Date): SourceStatusRowView {
  const prefix = `${toRegionLabel(status.region)} · ${toKindLabel(status.kind)}`;
  if (status.lastCollectedAt === undefined) {
    return { code: status.code, title: status.displayName, detail: `${prefix} · 아직 모으는 중이에요` };
  }
  const lastCollectedLabel = `마지막 갱신 ${toDateTimeLabel(status.lastCollectedAt, now)}`;
  const failureSuffix = status.isLastCollectSucceeded ? '' : ' · 다음 주기에 다시 모아요';
  return { code: status.code, title: status.displayName, detail: `${prefix} · ${lastCollectedLabel}${failureSuffix}` };
}

/** 출처 요약 행 표시 내용 */
export interface SourceStatusSummaryView {
  detail: string;
  /** 마지막 시도 실패 또는 아직 못 모은 출처가 있음 */
  hasDelayedSource: boolean;
}

/** 지연 출처 판정: 마지막 시도 실패 또는 한 번도 못 모음 */
export function isSourceDelayed(status: CollectSourceStatus): boolean {
  return status.lastCollectedAt === undefined || !status.isLastCollectSucceeded;
}

/** 출처 상태 목록 > 요약 ("12곳 모두 정상" / "12곳 중 1곳 지연") */
export function toSourceStatusSummaryView(statuses: CollectSourceStatus[]): SourceStatusSummaryView {
  const delayedCount = statuses.filter(isSourceDelayed).length;
  if (delayedCount === 0) return { detail: `${statuses.length}곳 모두 정상`, hasDelayedSource: false };
  return { detail: `${statuses.length}곳 중 ${delayedCount}곳 지연`, hasDelayedSource: true };
}
