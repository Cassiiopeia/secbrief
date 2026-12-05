/**
 * Firebase Authentication 연동 (#127, 네이티브): 세션 구독, ID 토큰, 공급자 로그인·다시 로그인, Apple 토큰 철회, 로그아웃, 사용자 삭제
 * @react-native-firebase/auth 는 이 파일에서만 import (웹은 firebase-auth-client.web.ts 빈 구현)
 * 세션·토큰 갱신은 Firebase SDK 가 기기에서 함 (자체 세션 없음)
 */
import {
  AppleAuthProvider,
  type AuthCredential,
  type AuthProvider,
  GoogleAuthProvider,
  OAuthProvider,
  deleteUser,
  getAuth,
  getIdToken,
  onAuthStateChanged,
  reauthenticateWithCredential,
  reauthenticateWithPopup,
  revokeToken,
  signInWithCredential,
  signInWithPopup,
  signOut,
  type User,
} from '@react-native-firebase/auth';
import { Platform } from 'react-native';

import { AUTH_SIGN_IN_CANCELLED_ERROR_CODE, AUTH_SIGN_IN_FAILED_ERROR_CODE, AppFailure } from '@/core/error/app-failure';

import type { AccountProvider, SignedInAccount } from '../models/account';
import { requestAppleCredential } from './apple-sign-in-client';
import { clearGoogleSignIn, requestGoogleIdToken } from './google-sign-in-client';

/** 공급자 로그인 결과: iOS Apple 이면 토큰 철회용 인가 코드 (계정 삭제 때만 씀) */
export interface ProviderSignInOutcome {
  appleAuthorizationCode?: string;
}

// Firebase 공급자 id <-> 앱 공급자
const PROVIDER_BY_FIREBASE_ID: Record<string, AccountProvider> = { 'google.com': 'GOOGLE', 'apple.com': 'APPLE' };
const APPLE_FIREBASE_PROVIDER_ID = 'apple.com';

/** 이 기기에서 로그인을 쓸 수 있는지 (네이티브: 가능, 웹: 불가) */
export function isAccountSignInSupported(): boolean {
  return true;
}

/** 로그인 상태 구독 (처음 1번 지금 상태를 바로 알림) > 해제 함수 */
export function subscribeSignedInAccount(listener: (account: SignedInAccount | undefined) => void): () => void {
  return onAuthStateChanged(getAuth(), (user) => listener(toSignedInAccount(user)));
}

/** 지금 ID 토큰 (로그인 안 됨 > undefined, 만료 전이면 SDK 가 새로 받음) */
export async function findIdToken(): Promise<string | undefined> {
  const user = getAuth().currentUser;
  return user === null ? undefined : getIdToken(user);
}

/** 공급자 로그인 > Firebase 로그인 (닫음 AUTH_SIGN_IN_CANCELLED, 실패 AUTH_SIGN_IN_FAILED) */
export async function signInWithProvider(provider: AccountProvider): Promise<ProviderSignInOutcome> {
  return runProviderFlow(async () => {
    if (provider === 'APPLE' && Platform.OS !== 'ios') {
      // Android Apple: Firebase 웹 흐름 (Custom Tab, §3.6 플래그가 켜졌을 때만 버튼이 보임)
      await signInWithPopup(getAuth(), toAppleWebProvider());
      return {};
    }
    const providerCredential = await requestProviderCredential(provider);
    await signInWithCredential(getAuth(), providerCredential.credential);
    return { appleAuthorizationCode: providerCredential.appleAuthorizationCode };
  });
}

/** 같은 공급자로 다시 로그인 (계정 삭제 전 Firebase 최근 로그인 요구, iOS Apple 은 새 인가 코드) */
export async function reauthenticateWithProvider(provider: AccountProvider): Promise<ProviderSignInOutcome> {
  const user = getAuth().currentUser;
  if (user === null) throw new AppFailure(AUTH_SIGN_IN_FAILED_ERROR_CODE, '로그인 정보를 확인하지 못했어요. 다시 로그인해 주세요.');
  return runProviderFlow(async () => {
    if (provider === 'APPLE' && Platform.OS !== 'ios') {
      await reauthenticateWithPopup(user, toAppleWebProvider());
      return {};
    }
    const providerCredential = await requestProviderCredential(provider);
    await reauthenticateWithCredential(user, providerCredential.credential);
    return { appleAuthorizationCode: providerCredential.appleAuthorizationCode };
  });
}

/** Apple 토큰 철회 (iOS 만 동작: Firebase 가 Apple /auth/revoke 호출) */
export async function revokeAppleToken(authorizationCode: string): Promise<void> {
  await revokeToken(getAuth(), authorizationCode);
}

/** Firebase 로그아웃 + Google 선택 기억 지우기 */
export async function signOutFirebase(): Promise<void> {
  await signOut(getAuth());
  await clearGoogleSignIn();
}

/** Firebase 사용자 삭제 (로그인 상태가 아니면 할 일 없음) */
export async function deleteFirebaseUser(): Promise<void> {
  const user = getAuth().currentUser;
  if (user === null) return;
  await deleteUser(user);
  await clearGoogleSignIn();
}

/** 공급자 창 > Firebase 자격 (닫으면 취소 실패) */
async function requestProviderCredential(
  provider: AccountProvider,
): Promise<{ credential: AuthCredential; appleAuthorizationCode?: string }> {
  if (provider === 'GOOGLE') {
    const idToken = await requestGoogleIdToken();
    if (idToken === undefined) throw toCancelledFailure();
    return { credential: GoogleAuthProvider.credential(idToken) };
  }
  const appleCredential = await requestAppleCredential();
  if (appleCredential === undefined) throw toCancelledFailure();
  return {
    credential: AppleAuthProvider.credential(appleCredential.identityToken, appleCredential.rawNonce),
    appleAuthorizationCode: appleCredential.authorizationCode,
  };
}

/** 공급자 흐름 실행: 취소는 그대로, 그 밖의 예외는 로그인 실패로 */
async function runProviderFlow<T>(flow: () => Promise<T>): Promise<T> {
  try {
    return await flow();
  } catch (error) {
    if (error instanceof AppFailure) throw error;
    if (isFirebaseCancellation(error)) throw toCancelledFailure();
    throw new AppFailure(AUTH_SIGN_IN_FAILED_ERROR_CODE, '로그인하지 못했어요. 잠시 뒤 다시 시도해 주세요.');
  }
}

// Android Apple 웹 흐름 공급자 (OAuthProvider 클래스 선언이 AuthProvider 와 private 칸이 달라 같은 모양으로 넘김)
function toAppleWebProvider(): AuthProvider {
  return new OAuthProvider(APPLE_FIREBASE_PROVIDER_ID) as unknown as AuthProvider;
}

// Android Apple 웹 흐름을 닫았을 때 Firebase 오류 코드
function isFirebaseCancellation(error: unknown): boolean {
  const code = (error as { code?: unknown }).code;
  return code === 'auth/web-context-cancelled' || code === 'auth/user-cancelled';
}

function toCancelledFailure(): AppFailure {
  return new AppFailure(AUTH_SIGN_IN_CANCELLED_ERROR_CODE, '로그인을 닫았어요.');
}

/** Firebase 사용자 > 로그인 정보 (공급자는 첫 연결 공급자, 모르는 공급자면 로그인 안 됨으로 봄) */
function toSignedInAccount(user: User | null): SignedInAccount | undefined {
  if (user === null) return undefined;
  const provider = user.providerData.map((providerInfo: { providerId: string }) => PROVIDER_BY_FIREBASE_ID[providerInfo.providerId]).find((value): value is AccountProvider => value !== undefined);
  return provider === undefined ? undefined : { provider };
}
