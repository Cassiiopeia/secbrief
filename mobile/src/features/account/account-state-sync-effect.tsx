import { type QueryClient, useQueryClient } from '@tanstack/react-query';
import { useEffect } from 'react';
import { AppState } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import { readIsDeviceStateDecisionPending } from '@/data/sources/account-device-storage';
import { fetchAccountState } from '@/data/sources/account-source';
import { showSbToast } from '@/design';

import { syncAccountAlertPush } from '../notifications/account-alert-push';
import { overwriteDeviceCopy } from './account-device-copy';
import { readSignedInAccount, startAccountSession, useSignedInAccount } from './account-session';
import { endSignedInDeviceState, isSignInFlowRunning, resumeSignIn } from './account-sign-in-service';
import { ACCOUNT_TEXTS } from './account-texts';
import { readOpenedDeviceStateMoveQuestion } from './device-state-move-store';

// 서버 ErrorCode: 다른 기기에서 계정을 지움 (이 기기는 로그아웃 상태로 맞춤)
const ACCOUNT_NOT_FOUND_ERROR_CODE = 'ACCOUNT_NOT_FOUND';

// 장기 미사용 삭제 예정 안내를 이번 실행에 보였는지 (§5: 앱을 열면 1번)
let isDeletionNoticeShown = false;

/**
 * 계정 세션 시작 + 계정 상태 동기화 (루트 레이아웃에 1번, #127 M8)
 * 로그인 상태가 되면·앱이 앞으로 오면 GET /api/v1/me/state > 기기 사본 덮어쓰기. 실패는 조용히 넘김 (기기 사본으로 계속)
 * 옮기기 답을 기다리는 중이면 덮지 않음 (로그인 흐름이 끊겼으면 이어서 다시 물음, #239)
 */
export function AccountStateSyncEffect() {
  const queryClient = useQueryClient();
  const signedInAccount = useSignedInAccount();

  useEffect(() => {
    startAccountSession();
  }, []);

  useEffect(() => {
    if (signedInAccount === undefined) return;
    void syncAccountState(queryClient);
    const subscription = AppState.addEventListener('change', (appStateStatus) => {
      if (appStateStatus === 'active') void syncAccountState(queryClient);
    });
    return () => subscription.remove();
  }, [queryClient, signedInAccount]);
  return null;
}

/** 계정 상태 1번 받기 > 기기 사본 덮어쓰기 > 구독 알림 기기 등록 > 정리 취소 안내 (실행당 1번). 계정이 없어졌으면 로그아웃 */
async function syncAccountState(queryClient: QueryClient): Promise<void> {
  // 로그인·로그아웃 때만 새 객체 (요청 전후 비교 > 세션 전환 감지)
  const accountAtRequest = readSignedInAccount();
  if (accountAtRequest === undefined) return;
  try {
    if (await readIsDeviceStateDecisionPending()) {
      if (!isSignInFlowRunning() && readOpenedDeviceStateMoveQuestion() === undefined) await resumeSignIn(queryClient);
      return;
    }
    const accountState = await fetchAccountState();
    // 조회 중 세션이 바뀌면 앞 세션의 값은 버림
    if (readSignedInAccount() !== accountAtRequest) return;
    await overwriteDeviceCopy(queryClient, accountState);
    await syncAccountAlertPush(queryClient); // (계정 구독 알림을 받을 기기, #426)
    if (accountState.cancelledDeletionOn !== undefined && !isDeletionNoticeShown) {
      isDeletionNoticeShown = true;
      showSbToast(ACCOUNT_TEXTS.toDeletionCancelledMessage(accountState.cancelledDeletionOn));
    }
  } catch (error) {
    if (readSignedInAccount() !== accountAtRequest) return;
    if (toAppFailure(error).errorCode === ACCOUNT_NOT_FOUND_ERROR_CODE) await endSignedInDeviceState(queryClient).catch(() => undefined);
  }
}
