/**
 * 로그인·로그아웃 (#127 §4): 공급자 로그인 > 기기 데이터 모으기 > 서버 로그인·합치기 > 합친 값으로 기기 사본 덮어쓰기
 * 서버 로그인이 실패하면 Firebase 도 로그아웃 (기기와 서버가 어긋난 반쪽 로그인 방지)
 * 로그아웃은 기기 사본·알림을 그대로 두고 계정 연결만 끊음
 */
import type { QueryClient } from '@tanstack/react-query';

import type { AccountProvider, AccountSignInResult } from '@/data/models/account';
import { signInAccount, signOutAccount } from '@/data/sources/account-source';
import { readStoredAlertDigestSettings, readStoredAlertInterests } from '@/data/sources/alert-interest-storage';
import { readOrCreateInstallationId } from '@/data/sources/feedback-outbox-storage';
import { signInWithProvider, signOutFirebase } from '@/data/sources/firebase-auth-client';
import { readReadArticleIds } from '@/data/sources/read-article-storage';
import { readStoredSavedArticles } from '@/data/sources/saved-article-storage';

import { findPushTokenWithoutAsking } from '../notifications/push-registration-service';
import { overwriteDeviceCopy } from './account-device-copy';
import { toAppPlatform } from './app-platform';

/** 로그인 + 기기 데이터 합치기 > 서버 결과 (취소·실패는 AppFailure) */
export async function signInAndMergeDeviceState(provider: AccountProvider, queryClient: QueryClient): Promise<AccountSignInResult> {
  await signInWithProvider(provider);
  try {
    const result = await signInAccount({
      installationId: await readOrCreateInstallationId(),
      platform: toAppPlatform(),
      pushToken: (await findPushTokenWithoutAsking()) ?? null,
      deviceState: await readDeviceState(),
    });
    await overwriteDeviceCopy(queryClient, result.mergedState);
    return result;
  } catch (error) {
    await signOutFirebase().catch(() => undefined); // (서버 실패 시 반쪽 로그인 정리)
    throw error;
  }
}

/** 로그아웃: 서버 기기 연결 끊기(실패해도 계속) > Firebase 로그아웃. 기기 사본은 남김 */
export async function signOutKeepingDeviceCopy(): Promise<void> {
  const pushToken = await findPushTokenWithoutAsking();
  await signOutAccount(pushToken).catch(() => undefined);
  await signOutFirebase();
}

/** 합칠 기기 데이터 4개: 관심 기술, 받는 방식, 저장, 읽음 */
async function readDeviceState() {
  const [interests, digest, savedArticles, readArticleIds] = await Promise.all([
    readStoredAlertInterests(),
    readStoredAlertDigestSettings(),
    readStoredSavedArticles(),
    readReadArticleIds(),
  ]);
  return { interests, digest, savedArticles, readArticleIds };
}
