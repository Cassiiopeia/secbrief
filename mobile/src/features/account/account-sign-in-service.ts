/**
 * 로그인·로그아웃 (#127·#239, 설계 §8): 공급자 로그인 > 서버 로그인 > 계정에 없는 기기 값이 있으면 옮기기 질문 > 계정 값으로 기기 맞춤
 * 답을 받기 전에는 계정 값으로 기기를 덮지 않고, 이 기기 푸시도 계정에 잇지 않음 (앱을 껐다 켜면 다시 물음)
 * 로그인 도중 실패하면 Firebase 도 로그아웃 (기기와 서버가 어긋난 반쪽 로그인 방지)
 */
import type { QueryClient } from '@tanstack/react-query';

import type { AccountProvider, AccountSignInResult, AccountSyncedState } from '@/data/models/account';
import { readDeviceStateBackup, saveDeviceStateBackup, saveIsDeviceStateDecisionPending } from '@/data/sources/account-device-storage';
import { answerDeviceStateMerge, signInAccount, signOutAccount } from '@/data/sources/account-source';
import { readStoredAlertDigestSettings, readStoredAlertInterests } from '@/data/sources/alert-interest-storage';
import { signInWithProvider, signOutFirebase } from '@/data/sources/firebase-auth-client';
import { readReadArticleIds } from '@/data/sources/read-article-storage';

import { findPushTokenWithoutAsking, syncPushRegistrationOnLaunch } from '../notifications/push-registration-service';
import { forgetCurrentPushUnlinkKey, queueCurrentPushUnlink, rememberPushUnlinkKey, sendPendingPushUnlinks } from '../notifications/push-unlink-service';
import { overwriteDeviceCopy } from './account-device-copy';
import { ACCOUNT_QUERY_KEY_ROOT } from './account-query-keys';
import { setIsServerSignInRunning } from './account-session';
import { toAppPlatform } from './app-platform';
import { toDeviceStateMoveLines } from './device-state-move';
import { closeDeviceStateMoveSheet, openDeviceStateMoveSheet, type DeviceStateMoveQuestion } from './device-state-move-store';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY, SAVED_ARTICLE_ITEMS_QUERY_KEY } from '../saved-articles/saved-article-query-keys';
import { rememberLastSignInProvider } from './use-sign-in-options';

/** 로그인 결과: completed 끝남, awaitingDeviceStateAnswer 옮기기 시트를 띄움 */
export type SignInProgress = 'completed' | 'awaitingDeviceStateAnswer';

// 로그인 흐름이 도는 중 (앱 상태 동기화가 같은 질문을 다시 열지 않게)
let isSignInRunning = false;

export function isSignInFlowRunning(): boolean {
  return isSignInRunning;
}

/** 공급자 로그인 > 서버 로그인 > 옮기기 판단 (취소·실패는 AppFailure) */
export async function signInAndPrepareDeviceState(provider: AccountProvider, queryClient: QueryClient): Promise<SignInProgress> {
  isSignInRunning = true;
  setIsServerSignInRunning(true); // (Firebase 로그인 직후 ~ 서버 가입 끝까지 me/* 조회 보류)
  try {
    await sendPendingPushUnlinks(); // (이전 계정 연결이 남아 있으면 먼저 풂)
    await saveIsDeviceStateDecisionPending(true); // (Firebase 로그인 직후의 상태 동기화보다 먼저)
    await signInWithProvider(provider);
    const progress = await continueSignIn(queryClient);
    await rememberLastSignInProvider(queryClient, provider).catch(() => undefined);
    return progress;
  } catch (error) {
    await abandonSignIn();
    throw error;
  } finally {
    isSignInRunning = false; // (성공·실패 공통)
    setIsServerSignInRunning(false);
  }
}

/** 답을 못 받고 끝난 로그인 이어서 (앱 재시작): 실패하면 다음 동기화 때 다시 */
export async function resumeSignIn(queryClient: QueryClient): Promise<void> {
  if (isSignInRunning) return;
  isSignInRunning = true;
  setIsServerSignInRunning(true);
  try {
    await continueSignIn(queryClient);
  } finally {
    isSignInRunning = false;
    setIsServerSignInRunning(false);
  }
}

/** 옮기기 답: 옮기기 > 서버 합친 값 / 옮기지 않기 > 계정 값 (첫 계정이면 기기 값을 보관해 로그아웃 때 되돌림) */
export async function completeDeviceStateAnswer(question: DeviceStateMoveQuestion, shouldMove: boolean, queryClient: QueryClient): Promise<void> {
  const accountState = await answerDeviceStateMerge(shouldMove ? question.deviceState : undefined);
  if (!shouldMove && question.isFirstAccount) await saveDeviceStateBackup(question.deviceState);
  await finishSignIn(accountState, queryClient);
  closeDeviceStateMoveSheet();
}

/** 로그인 그만두기 (옮기기 시트를 닫음·로그인 실패): 기기 값은 그대로 */
export async function abandonSignIn(): Promise<void> {
  closeDeviceStateMoveSheet();
  await queueCurrentPushUnlink();
  await sendPendingPushUnlinks();
  await signOutFirebase().catch(() => undefined);
  await saveIsDeviceStateDecisionPending(false).catch(() => undefined);
}

/**
 * 로그아웃: 해제 키를 대기로 > 서버 로그아웃(실패해도 계속) > 해제 키로 연결 끊기 > Firebase 로그아웃 > 보관한 기기 값 되돌리기
 * 오프라인이면 해제는 다음 앱 실행·로그인 때. 그 밖의 기기 사본은 남김
 */
export async function signOutKeepingDeviceCopy(queryClient: QueryClient): Promise<void> {
  const pushToken = await findPushTokenWithoutAsking();
  await queueCurrentPushUnlink();
  await signOutAccount(pushToken).catch(() => undefined);
  await sendPendingPushUnlinks(); // (알림 권한이 꺼져 토큰을 모를 때도 연결이 풀리게)
  await endSignedInDeviceState(queryClient);
}

/** 서버에 계정이 없어진 뒤 (계정 삭제·다른 기기에서 삭제): Firebase 로그아웃 > 보관한 기기 값 되돌리기 */
export async function endSignedInDeviceState(queryClient: QueryClient): Promise<void> {
  await signOutFirebase();
  await forgetCurrentPushUnlinkKey(); // (계정 삭제: 서버가 이미 연결을 풂)
  await saveIsDeviceStateDecisionPending(false);
  // 이 계정의 저장 목록이 다음 로그인에 남지 않게
  queryClient.removeQueries({ queryKey: SAVED_ARTICLE_ENTRIES_QUERY_KEY });
  queryClient.removeQueries({ queryKey: SAVED_ARTICLE_ITEMS_QUERY_KEY });
  queryClient.removeQueries({ queryKey: ACCOUNT_QUERY_KEY_ROOT });
  const backup = await readDeviceStateBackup();
  if (backup === undefined) return;
  await overwriteDeviceCopy(queryClient, backup);
  await saveDeviceStateBackup(undefined);
  await syncPushRegistrationOnLaunch().catch(() => undefined); // (서버 기기 행도 되돌린 값으로)
}

/** 서버 로그인(푸시 연결 전) > 옮길 줄이 있으면 질문, 없으면 바로 마무리 */
async function continueSignIn(queryClient: QueryClient): Promise<SignInProgress> {
  const result = await signInAccount({ platform: toAppPlatform(), pushToken: null });
  void queryClient.invalidateQueries({ queryKey: ACCOUNT_QUERY_KEY_ROOT }); // (서버 로그인 전에 받은 계정 상태는 옛 값)
  const deviceState = await readDeviceState();
  const isFirstAccount = !result.isDeviceStateMergeAnswered;
  const lines = toDeviceStateMoveLines(deviceState, result.mergedState, isFirstAccount);
  if (lines.length > 0) {
    openDeviceStateMoveSheet({ isFirstAccount, lines, deviceState });
    return 'awaitingDeviceStateAnswer';
  }
  await finishSignIn(await toAnsweredState(result), queryClient);
  return 'completed';
}

// 첫 계정인데 옮길 값이 없으면 답한 것으로 표시 (다음부터 첫 계정이 아님)
async function toAnsweredState(result: AccountSignInResult): Promise<AccountSyncedState> {
  return result.isDeviceStateMergeAnswered ? result.mergedState : answerDeviceStateMerge(undefined);
}

/** 계정 값으로 기기 맞춤 > 대기 해제 > 이 기기 푸시를 계정에 연결(실패는 넘김: 다음 기기 등록 때 이어짐) */
async function finishSignIn(accountState: AccountSyncedState, queryClient: QueryClient): Promise<void> {
  await overwriteDeviceCopy(queryClient, accountState);
  await saveIsDeviceStateDecisionPending(false);
  const pushToken = await findPushTokenWithoutAsking();
  if (pushToken === undefined) return;
  const linkResult = await signInAccount({ platform: toAppPlatform(), pushToken }).catch(() => undefined);
  await rememberPushUnlinkKey(pushToken, linkResult?.unlinkKey);
}

/** 옮길 수 있는 기기 값: 관심 기술, 받는 방식, 읽음 (저장은 기기에 없음, #240) */
async function readDeviceState(): Promise<AccountSyncedState> {
  const [interests, digest, readArticleIds] = await Promise.all([readStoredAlertInterests(), readStoredAlertDigestSettings(), readReadArticleIds()]);
  return { interests, digest, savedArticles: [], readArticleIds };
}
