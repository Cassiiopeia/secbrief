/**
 * 로그인 v2 흐름 (#239): 옮길 줄 판단, 로그인 > 옮기기 답 > 기기 맞춤 순서, 로그인 게이트 이어 하기, 계정 삭제 순서
 * (서버·Firebase·저장소는 가짜)
 */
import { QueryClient } from '@tanstack/react-query';
import type { AccountSyncedState } from '@/data/models/account';
import { DEFAULT_ALERT_DIGEST_SETTINGS, EMPTY_ALERT_INTERESTS } from '@/data/models/alert-interest';
import * as deviceStorage from '@/data/sources/account-device-storage';
import * as accountSource from '@/data/sources/account-source';
import * as interestStorage from '@/data/sources/alert-interest-storage';
import * as authClient from '@/data/sources/firebase-auth-client';
import * as readStorage from '@/data/sources/read-article-storage';
import * as deviceCopy from '@/features/account/account-device-copy';
import { deleteSignedInAccount } from '@/features/account/account-deletion-flow';
import { signInAndPrepareDeviceState, } from '@/features/account/account-sign-in-service';
import { closeDeviceStateMoveSheet, readOpenedDeviceStateMoveQuestion } from '@/features/account/device-state-move-store';
import { closeLoginSheet, } from '@/features/account/login-sheet-store';
import { discardPendingSignInAction, } from '@/features/account/sign-in-gate';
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
jest.mock('@/features/notifications/push-unlink-service', () => ({
  forgetCurrentPushUnlinkKey: jest.fn(),
  queueCurrentPushUnlink: jest.fn(),
  rememberPushUnlinkKey: jest.fn(),
  sendPendingPushUnlinks: jest.fn(),
}));
jest.mock('@/data/sources/usage-event-source', () => ({ sendUsageEvent: jest.fn() }));
jest.mock('@/features/account/account-device-copy', () => ({ overwriteDeviceCopy: jest.fn() }));
jest.mock('@/features/account/account-session', () => ({ readSignedInAccount: jest.fn(), setIsServerSignInRunning: jest.fn() }));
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
