/**
 * 로그인 때 계정으로 옮길 기기 값 (#239, 설계 §8): 계정에 없는 기기 값 > 옮기기 시트의 줄
 * 줄 3개: 관심 기술, 받는 방식·시각(첫 계정만, 쓰던 계정은 계정 값 유지), 최근 본 소식. 줄이 없으면 묻지 않음
 */
import type { AccountSyncedState } from '@/data/models/account';
import { type AlertInterests, DEFAULT_ALERT_DIGEST_SETTINGS } from '@/data/models/alert-interest';

export type DeviceStateMoveLine =
  | { kind: 'interests'; count: number }
  | { kind: 'digest' }
  | { kind: 'readArticles'; count: number };

export function toDeviceStateMoveLines(
  deviceState: AccountSyncedState,
  accountState: AccountSyncedState,
  isFirstAccount: boolean,
): DeviceStateMoveLine[] {
  const lines: DeviceStateMoveLine[] = [];
  const interestCount = countMissingInterests(deviceState.interests, accountState.interests);
  if (interestCount > 0) lines.push({ kind: 'interests', count: interestCount });
  if (isFirstAccount && isChangedDigest(deviceState, accountState)) lines.push({ kind: 'digest' });
  const accountReadArticleIds = new Set(accountState.readArticleIds);
  const readArticleCount = deviceState.readArticleIds.filter((articleId) => !accountReadArticleIds.has(articleId)).length;
  if (readArticleCount > 0) lines.push({ kind: 'readArticles', count: readArticleCount });
  return lines;
}

function countMissingInterests(deviceInterests: AlertInterests, accountInterests: AlertInterests): number {
  const kinds = ['productCodes', 'fieldCodes', 'ecosystemCodes'] as const;
  return kinds.reduce((count, kind) => count + deviceInterests[kind].filter((code) => !accountInterests[kind].includes(code)).length, 0);
}

// 기본값 그대로인 기기는 옮길 것이 없음
function isChangedDigest({ digest }: AccountSyncedState, accountState: AccountSyncedState): boolean {
  const isDefault = isSameDigest(digest, DEFAULT_ALERT_DIGEST_SETTINGS);
  return !isDefault && !isSameDigest(digest, accountState.digest);
}

function isSameDigest(left: AccountSyncedState['digest'], right: AccountSyncedState['digest']): boolean {
  return left.deliveryMode === right.deliveryMode && left.digestTime === right.digestTime;
}
