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

function subscribeAccountSession(listener: AccountSessionListener): () => void {
  sessionListeners.add(listener);
  return () => sessionListeners.delete(listener);
}
