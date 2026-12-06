/**
 * 로그인 세션 상태 (앱 전체 하나, #127): Firebase 로그인 상태 구독 > 지금 공급자. 화면은 useSignedInAccount 로만 읽음
 * 세션·토큰 갱신은 Firebase SDK 가 함. 여기서는 구독 결과와 API 토큰 연결만
 */
import { useSyncExternalStore } from 'react';

import type { SignedInAccount } from '@/data/models/account';
import { findIdToken, isAccountSignInSupported, subscribeSignedInAccount } from '@/data/sources/firebase-auth-client';
import { registerApiAuthTokenProvider } from '@/data/sources/secbrief-api-client';

type AccountSessionListener = () => void;

let currentSignedInAccount: SignedInAccount | undefined;
let isSessionStarted = false;
// 서버 가입 호출이 도는 중 (이 동안 서버에는 계정이 아직 없을 수 있음)
let isServerSignInRunning = false;
const sessionListeners = new Set<AccountSessionListener>();

/** 세션 시작 (앱 시작 때 1번): 로그인 경로 요청에 토큰 붙이기 + 로그인 상태 구독 */
export function startAccountSession(): void {
  if (isSessionStarted) return;
  isSessionStarted = true;
  registerApiAuthTokenProvider(findIdToken);
  subscribeSignedInAccount((signedInAccount) => {
    currentSignedInAccount = signedInAccount;
    sessionListeners.forEach((listener) => listener());
  });
}

/** 지금 로그인한 계정 (화면 밖 서비스용) */
export function readSignedInAccount(): SignedInAccount | undefined {
  return currentSignedInAccount;
}

/** 이 기기에서 로그인을 쓸 수 있는지 (웹은 로그인 구역을 숨김) */
export function canUseAccountSignIn(): boolean {
  return isAccountSignInSupported();
}

/** 지금 로그인한 계정 (로그인 안 됨 > undefined, 바뀌면 다시 그림) */
export function useSignedInAccount(): SignedInAccount | undefined {
  return useSyncExternalStore(subscribeAccountSession, readSignedInAccount, readSignedInAccount);
}

/** 서버 가입 호출의 진행 상태 바꾸기 (끝나면 계정 조회가 시작되도록 구독자를 깨움) */
export function setIsServerSignInRunning(isRunning: boolean): void {
  if (isServerSignInRunning === isRunning) return;
  isServerSignInRunning = isRunning;
  sessionListeners.forEach((listener) => listener());
}

/** 서버 계정 값을 불러도 되는지 (화면 밖 서비스·테스트용 스냅숏) */
export function readCanReadServerAccount(): boolean {
  return currentSignedInAccount !== undefined && !isServerSignInRunning;
}

/** 서버 계정 값(me/*)을 불러도 되는지: 로그인했고 서버 가입 호출이 끝남 (가입 전 호출은 ACCOUNT_NOT_FOUND 404, #312) */
export function useCanReadServerAccount(): boolean {
  return useSyncExternalStore(subscribeAccountSession, readCanReadServerAccount, readCanReadServerAccount);
}

function subscribeAccountSession(listener: AccountSessionListener): () => void {
  sessionListeners.add(listener);
  return () => sessionListeners.delete(listener);
}
