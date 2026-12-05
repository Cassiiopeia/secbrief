import type { AlertDigestSettings, AlertInterests } from '@/data/models/alert-interest';
import { readIsDeviceStateDecisionPending } from '@/data/sources/account-device-storage';
import { postAccountReadArticles, saveAccountDigest, saveAccountInterests } from '@/data/sources/account-source';

import { readSignedInAccount } from './account-session';

// 읽음 한 번에 보내는 최대 개수 (서버 제한)
const MAXIMUM_READ_ARTICLES_PER_REQUEST = 50;

/**
 * 로그인 중이면 관심 기술·받는 방식을 계정에 먼저 저장 (#127 §4: 로그인 기기의 원본은 계정)
 * 기기 등록(PUT /push-devices)보다 먼저: 서버가 기기 등록 때 계정 값을 돌려주므로 순서가 바뀌면 이전 값으로 덮임. 실패는 AppFailure
 */
export async function saveAccountAlertSettingsIfSignedIn(interests: AlertInterests, digest?: AlertDigestSettings): Promise<void> {
  if (readSignedInAccount() === undefined || (await readIsDeviceStateDecisionPending())) return;
  await saveAccountInterests(interests);
  if (digest !== undefined) await saveAccountDigest(digest);
}

/** 로그인 중이면 읽은 기사를 계정에 더함 (실패는 조용히 넘김: 다음 상태 동기화 때 기기 값이 덮임) */
export function sendAccountReadArticlesIfSignedIn(articleIds: string[]): void {
  if (readSignedInAccount() === undefined) return;
  for (let startIndex = 0; startIndex < articleIds.length; startIndex += MAXIMUM_READ_ARTICLES_PER_REQUEST) {
    void postAccountReadArticles(articleIds.slice(startIndex, startIndex + MAXIMUM_READ_ARTICLES_PER_REQUEST)).catch(() => undefined);
  }
}
