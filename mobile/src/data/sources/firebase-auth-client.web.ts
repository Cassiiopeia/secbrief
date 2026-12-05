/**
 * Firebase Authentication 웹 빈 구현 (#127): RNFirebase 는 네이티브 전용이라 웹은 로그인 구역을 숨김
 * firebase-auth-client.ts 와 같은 이름·모양 (호출되면 로그인 실패)
 */
import { AUTH_SIGN_IN_FAILED_ERROR_CODE, AppFailure } from '@/core/error/app-failure';

import type { AccountProvider, SignedInAccount } from '../models/account';

export interface ProviderSignInOutcome {
  appleAuthorizationCode?: string;
}

const toUnsupportedFailure = () => new AppFailure(AUTH_SIGN_IN_FAILED_ERROR_CODE, '이 기기에서는 로그인할 수 없어요.');

export function isAccountSignInSupported(): boolean {
  return false;
}

export function subscribeSignedInAccount(listener: (account: SignedInAccount | undefined) => void): () => void {
  listener(undefined);
  return () => undefined;
}

export async function findIdToken(): Promise<string | undefined> {
  return undefined;
}

export async function signInWithProvider(_provider: AccountProvider): Promise<ProviderSignInOutcome> {
  throw toUnsupportedFailure();
}

export async function reauthenticateWithProvider(_provider: AccountProvider): Promise<ProviderSignInOutcome> {
  throw toUnsupportedFailure();
}

export async function revokeAppleToken(_authorizationCode: string): Promise<void> {
  throw toUnsupportedFailure();
}

export async function signOutFirebase(): Promise<void> {}

export async function deleteFirebaseUser(): Promise<void> {}
