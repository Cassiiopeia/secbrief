/**
 * 로그인 v2 흐름 (#239): 옮길 줄 판단, 로그인 > 옮기기 답 > 기기 맞춤 순서, 로그인 게이트 이어 하기, 계정 삭제 순서
 * (서버·Firebase·저장소는 가짜)
 */
import { QueryClient } from '@tanstack/react-query';

import { toAccountSignInResult, toSignInOptions } from '@/data/mappers/account-mapper';
import type { AccountSyncedState } from '@/data/models/account';
import { DEFAULT_ALERT_DIGEST_SETTINGS, EMPTY_ALERT_INTERESTS } from '@/data/models/alert-interest';
import * as deviceStorage from '@/data/sources/account-device-storage';
import * as accountSource from '@/data/sources/account-source';
import * as interestStorage from '@/data/sources/alert-interest-storage';
import * as authClient from '@/data/sources/firebase-auth-client';
import * as readStorage from '@/data/sources/read-article-storage';
import * as savedStorage from '@/data/sources/saved-article-storage';
import * as deviceCopy from '@/features/account/account-device-copy';
import { deleteSignedInAccount } from '@/features/account/account-deletion-flow';
import * as accountSession from '@/features/account/account-session';
import { completeDeviceStateAnswer, signInAndPrepareDeviceState, signOutKeepingDeviceCopy } from '@/features/account/account-sign-in-service';
import { toDeviceStateMoveLines } from '@/features/account/device-state-move';
import { closeDeviceStateMoveSheet, readOpenedDeviceStateMoveQuestion } from '@/features/account/device-state-move-store';
import { closeLoginSheet, readOpenedLoginSheetMode } from '@/features/account/login-sheet-store';
import { discardPendingSignInAction, runPendingSignInAction, runWhenSignedIn } from '@/features/account/sign-in-gate';
import * as pushService from '@/features/notifications/push-registration-service';

// 네이티브 모듈(저장소, Firebase, 알림)을 불러오지 않게 가짜를 직접 만듦
jest.mock('@/data/sources/account-device-storage', () => ({
  readDeviceStateBackup: jest.fn(),
  saveDeviceStateBackup: jest.fn(async () => undefined),
  saveIsDeviceStateDecisionPending: jest.fn(async () => undefined),
}));
jest.mock('@/data/sources/account-source', () => ({ answerDeviceStateMerge: jest.fn(), signInAccount: jest.fn(), signOutAccount: jest.fn() }));
jest.mock('@/data/sources/alert-interest-storage', () => ({ readStoredAlertInterests: jest.fn(), readStoredAlertDigestSettings: jest.fn() }));
jest.mock('@/data/sources/firebase-auth-client', () => ({ signInWithProvider: jest.fn(), signOutFirebase: jest.fn() }));
jest.mock('@/data/sources/read-article-storage', () => ({ readReadArticleIds: jest.fn() }));
jest.mock('@/data/sources/saved-article-storage', () => ({ readStoredSavedArticles: jest.fn() }));
jest.mock('@/features/notifications/push-unlink-service', () => ({
  forgetCurrentPushUnlinkKey: jest.fn(),
  queueCurrentPushUnlink: jest.fn(),
  rememberPushUnlinkKey: jest.fn(),
  sendPendingPushUnlinks: jest.fn(),
}));
jest.mock('@/data/sources/usage-event-source', () => ({ sendUsageEvent: jest.fn() }));
jest.mock('@/features/account/account-device-copy', () => ({ overwriteDeviceCopy: jest.fn() }));
jest.mock('@/features/account/account-session', () => ({ readSignedInAccount: jest.fn() }));
jest.mock('@/features/account/app-platform', () => ({ toAppPlatform: () => 'ANDROID' }));
jest.mock('@/features/account/use-sign-in-options', () => ({ rememberLastSignInProvider: jest.fn(async () => undefined) }));
jest.mock('@/features/notifications/push-registration-service', () => ({
  findPushTokenWithoutAsking: jest.fn(),
  syncPushRegistrationOnLaunch: jest.fn(),
}));

const EMPTY_STATE: AccountSyncedState = { interests: EMPTY_ALERT_INTERESTS, digest: DEFAULT_ALERT_DIGEST_SETTINGS, savedArticles: [], readArticleIds: [] };
const DEVICE_STATE: AccountSyncedState = {
  interests: { productCodes: ['fortios'], fieldCodes: ['network'], ecosystemCodes: [] },
  digest: { deliveryMode: 'IMMEDIATE', digestTime: '08:00' },
  savedArticles: [],
  readArticleIds: ['12', '9'],
};
const PUSH_TOKEN = 'ExponentPushToken[test]';

const source = jest.mocked(accountSource);
const auth = jest.mocked(authClient);
const backupStore = jest.mocked(deviceStorage);
const copy = jest.mocked(deviceCopy);
const push = jest.mocked(pushService);
const queryClient = new QueryClient();

function useDeviceState(state: AccountSyncedState) {
  jest.mocked(interestStorage.readStoredAlertInterests).mockResolvedValue(state.interests);
  jest.mocked(interestStorage.readStoredAlertDigestSettings).mockResolvedValue(state.digest);
  jest.mocked(readStorage.readReadArticleIds).mockResolvedValue(state.readArticleIds);
  jest.mocked(savedStorage.readStoredSavedArticles).mockResolvedValue(state.savedArticles);
}

function useSignInResult(isDeviceStateMergeAnswered: boolean, mergedState: AccountSyncedState = EMPTY_STATE) {
  source.signInAccount.mockResolvedValue({ accountId: '31', provider: 'KAKAO', isNewAccount: !isDeviceStateMergeAnswered, isDeviceStateMergeAnswered, mergedState });
}

beforeEach(() => {
  jest.clearAllMocks();
  closeDeviceStateMoveSheet();
  closeLoginSheet();
  discardPendingSignInAction();
  auth.signOutFirebase.mockResolvedValue(undefined);
  auth.signInWithProvider.mockResolvedValue(undefined);
  source.answerDeviceStateMerge.mockResolvedValue(EMPTY_STATE);
  source.signOutAccount.mockResolvedValue(undefined);
  push.findPushTokenWithoutAsking.mockResolvedValue(PUSH_TOKEN);
  push.syncPushRegistrationOnLaunch.mockResolvedValue([]);
});

describe('옮길 줄 판단', () => {
  test('첫 계정: 계정에 없는 관심 기술·기본값이 아닌 받는 방식·읽은 소식', () => {
    expect(toDeviceStateMoveLines(DEVICE_STATE, EMPTY_STATE, true)).toEqual([
      { kind: 'interests', count: 2 },
      { kind: 'digest' },
      { kind: 'readArticles', count: 2 },
    ]);
  });

  test('쓰던 계정: 받는 방식은 계정 값 유지, 계정에 이미 있는 값은 세지 않음', () => {
    const accountState = { ...EMPTY_STATE, interests: { ...EMPTY_ALERT_INTERESTS, productCodes: ['fortios'] }, readArticleIds: ['12', '9'] };
    expect(toDeviceStateMoveLines(DEVICE_STATE, accountState, false)).toEqual([{ kind: 'interests', count: 1 }]);
  });

  test('기기에 옮길 값이 없으면 묻지 않음', () => {
    expect(toDeviceStateMoveLines(EMPTY_STATE, DEVICE_STATE, true)).toEqual([]);
  });
});

describe('로그인과 옮기기 답', () => {
  test('옮길 값이 있으면 푸시를 잇지 않고 묻기만 하며 기기를 덮지 않음', async () => {
    useDeviceState(DEVICE_STATE);
    useSignInResult(false);
    await expect(signInAndPrepareDeviceState('KAKAO', queryClient)).resolves.toBe('awaitingDeviceStateAnswer');
    expect(source.signInAccount).toHaveBeenCalledTimes(1);
    expect(source.signInAccount).toHaveBeenCalledWith({ platform: 'ANDROID', pushToken: null });
    expect(copy.overwriteDeviceCopy).not.toHaveBeenCalled();
    expect(backupStore.saveIsDeviceStateDecisionPending).toHaveBeenLastCalledWith(true);
    expect(readOpenedDeviceStateMoveQuestion()?.isFirstAccount).toBe(true);
  });

  test.each([
    { isFirstAccount: true, shouldMove: true, isBackedUp: false },
    { isFirstAccount: true, shouldMove: false, isBackedUp: true },
    { isFirstAccount: false, shouldMove: false, isBackedUp: false },
  ])('답: 첫 계정 $isFirstAccount, 옮기기 $shouldMove > 기기 값 보관 $isBackedUp', async ({ isFirstAccount, shouldMove, isBackedUp }) => {
    useSignInResult(!isFirstAccount);
    await completeDeviceStateAnswer({ isFirstAccount, lines: [{ kind: 'digest' }], deviceState: DEVICE_STATE }, shouldMove, queryClient);
    expect(source.answerDeviceStateMerge).toHaveBeenCalledWith(shouldMove ? DEVICE_STATE : undefined);
    expect(backupStore.saveDeviceStateBackup).toHaveBeenCalledTimes(isBackedUp ? 1 : 0);
    expect(copy.overwriteDeviceCopy).toHaveBeenCalledWith(queryClient, EMPTY_STATE);
    expect(backupStore.saveIsDeviceStateDecisionPending).toHaveBeenLastCalledWith(false);
    expect(source.signInAccount).toHaveBeenLastCalledWith({ platform: 'ANDROID', pushToken: PUSH_TOKEN });
  });

  test('첫 계정인데 옮길 값이 없으면 답한 것으로 표시하고 끝냄', async () => {
    useDeviceState(EMPTY_STATE);
    useSignInResult(false);
    await expect(signInAndPrepareDeviceState('GOOGLE', queryClient)).resolves.toBe('completed');
    expect(source.answerDeviceStateMerge).toHaveBeenCalledWith(undefined);
    expect(readOpenedDeviceStateMoveQuestion()).toBeUndefined();
  });

  test('서버 로그인 실패: Firebase 로그아웃, 대기 해제, 기기는 그대로', async () => {
    useDeviceState(DEVICE_STATE);
    source.signInAccount.mockRejectedValue(new Error('server down'));
    await expect(signInAndPrepareDeviceState('KAKAO', queryClient)).rejects.toThrow('server down');
    expect(auth.signOutFirebase).toHaveBeenCalled();
    expect(backupStore.saveIsDeviceStateDecisionPending).toHaveBeenLastCalledWith(false);
    expect(copy.overwriteDeviceCopy).not.toHaveBeenCalled();
  });

  test('로그아웃하면 보관한 기기 값을 되돌리고 보관분을 지움', async () => {
    backupStore.readDeviceStateBackup.mockResolvedValue(DEVICE_STATE);
    await signOutKeepingDeviceCopy(queryClient);
    expect(copy.overwriteDeviceCopy).toHaveBeenCalledWith(queryClient, DEVICE_STATE);
    expect(backupStore.saveDeviceStateBackup).toHaveBeenCalledWith(undefined);
  });
});

describe('로그인 게이트', () => {
  test('로그아웃: 시트를 열고 로그인 뒤 1번만 실행', async () => {
    const run = jest.fn();
    runWhenSignedIn({ kind: 'SAVE', articleId: '12', run });
    expect(readOpenedLoginSheetMode()).toBe('SAVE');
    expect(run).not.toHaveBeenCalled();
    await runPendingSignInAction();
    await runPendingSignInAction();
    expect(run).toHaveBeenCalledTimes(1);
  });

  test('시트를 닫아 버린 동작은 실행하지 않음', async () => {
    const run = jest.fn();
    runWhenSignedIn({ kind: 'LIKE', articleId: '12', run });
    discardPendingSignInAction();
    await runPendingSignInAction();
    expect(run).not.toHaveBeenCalled();
  });

  test('로그인 중이면 시트 없이 바로 실행', () => {
    jest.mocked(accountSession.readSignedInAccount).mockReturnValueOnce({ provider: 'KAKAO' });
    const run = jest.fn();
    runWhenSignedIn({ kind: 'FOLLOW', articleId: '12', run });
    expect(run).toHaveBeenCalledTimes(1);
    expect(readOpenedLoginSheetMode()).toBeUndefined();
  });
});

describe('계정 삭제 순서', () => {
  const toClients = (calls: string[]) => ({
    reauthenticateWithApple: async () => (calls.push('reauthenticate'), 'code'),
    revokeAppleToken: async () => void calls.push('revoke'),
    deleteServerAccount: async () => void calls.push('delete'),
    endSignedInDeviceState: async () => void calls.push('signOut'),
    forgetLastSignInProvider: async () => void calls.push('forget'),
    reportAppleRevokeFailed: () => void calls.push('revokeFailed'),
  });

  test('카카오: 다시 로그인 없이 서버 삭제 > 로그아웃 > 최근 로그인 지움', async () => {
    const calls: string[] = [];
    await deleteSignedInAccount('KAKAO', 'IOS', toClients(calls));
    expect(calls).toEqual(['delete', 'signOut', 'forget']);
  });

  test('iOS Apple 만 다시 로그인 > 토큰 철회를 먼저', async () => {
    const calls: string[] = [];
    const result = await deleteSignedInAccount('APPLE', 'IOS', toClients(calls));
    expect(calls).toEqual(['reauthenticate', 'revoke', 'delete', 'signOut', 'forget']);
    expect(result.isAppleDisconnectGuideNeeded).toBe(false);
  });
});

describe('서버 응답 모양 (#238 계약)', () => {
  test('로그인 선택지: 순서와 계정 기능 여부, 모르는 값은 버림', () => {
    expect(toSignInOptions({ providers: ['KAKAO', 'APPLE', 'GOOGLE', 'NAVER'], isAccountFeatureEnabled: true })).toEqual({
      providers: ['KAKAO', 'APPLE', 'GOOGLE'],
      isAccountFeatureEnabled: true,
    });
    expect(toSignInOptions({ providers: ['GOOGLE'] }).isAccountFeatureEnabled).toBe(false);
  });

  test('로그인 응답의 옮기기 답 여부', () => {
    const response = { account: { id: 31, provider: 'KAKAO', isNewAccount: false, isDeviceStateMergeAnswered: true }, mergedState: {} };
    expect(toAccountSignInResult(response)).toMatchObject({ provider: 'KAKAO', isDeviceStateMergeAnswered: true });
  });
});
