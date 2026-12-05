/**
 * Firebase Authentication 연동 (#127·#239, 네이티브): 세션 구독, ID 토큰, 공급자 로그인, Apple 다시 로그인·토큰 철회, 로그아웃
 * 카카오: 카카오 ID 토큰 > 서버 커스텀 토큰 > signInWithCustomToken. 계정 삭제 때 Firebase 사용자는 서버가 지움
 * @react-native-firebase/auth 는 이 파일에서만 import (웹은 firebase-auth-client.web.ts 빈 구현)
 * 세션·토큰 갱신은 Firebase SDK 가 기기에서 함 (자체 세션 없음)
 */
import {
  AppleAuthProvider,
  type AuthCredential,
  type AuthProvider,
  GoogleAuthProvider,
  OAuthProvider,
  getAuth,
  getIdToken,
  onAuthStateChanged,
  reauthenticateWithCredential,
  revokeToken,
  signInWithCredential,
  signInWithCustomToken,
  signInWithPopup,
  signOut,
  type User,
} from '@react-native-firebase/auth';
import { getApps } from '@react-native-firebase/app';
import { Platform } from 'react-native';

import { AUTH_SIGN_IN_CANCELLED_ERROR_CODE, AUTH_SIGN_IN_FAILED_ERROR_CODE, AppFailure } from '@/core/error/app-failure';

import type { AccountProvider, SignedInAccount } from '../models/account';
import { requestAppleCredential } from './apple-sign-in-client';
import { requestKakaoCustomToken, requestKakaoNonce } from './auth-provider-source';
import { clearGoogleSignIn, requestGoogleIdToken } from './google-sign-in-client';
import { clearKakaoSignIn, isKakaoSignInConfigured, requestKakaoIdToken } from './kakao-sign-in-client';

// Firebase 공급자 id <-> 앱 공급자
const PROVIDER_BY_FIREBASE_ID: Record<string, AccountProvider> = { 'google.com': 'GOOGLE', 'apple.com': 'APPLE' };
const APPLE_FIREBASE_PROVIDER_ID = 'apple.com';
// 카카오(커스텀 토큰) 사용자의 Firebase uid 접두사 (서버 KakaoFirebaseUid 와 같음, providerData 는 비어 있음)
const KAKAO_FIREBASE_UID_PREFIX = 'kakao:';

/** 이 기기에서 로그인을 쓸 수 있는지 (네이티브: Firebase 설정 파일이 든 빌드만) */
export function isAccountSignInSupported(): boolean {
  return getApps().length > 0;
}

/** 이 빌드에서 그 공급자를 쓸 수 있는지 (카카오는 네이티브 앱 키 필요) */
export function isSignInProviderAvailable(provider: AccountProvider): boolean {
  return provider !== 'KAKAO' || isKakaoSignInConfigured();
}

/** 로그인 상태 구독 (처음 1번 지금 상태를 바로 알림) > 해제 함수 */
export function subscribeSignedInAccount(listener: (account: SignedInAccount | undefined) => void): () => void {
  if (!isAccountSignInSupported()) {
    listener(undefined);
    return () => undefined;
  }
  return onAuthStateChanged(getAuth(), (user) => listener(toSignedInAccount(user)));
}

/** 지금 ID 토큰 (로그인 안 됨 > undefined, 만료 전이면 SDK 가 새로 받음) */
export async function findIdToken(): Promise<string | undefined> {
  if (!isAccountSignInSupported()) return undefined;
  const user = getAuth().currentUser;
  return user === null ? undefined : getIdToken(user);
}

/** 공급자 로그인 > Firebase 로그인 (닫음 AUTH_SIGN_IN_CANCELLED, 실패 AUTH_SIGN_IN_FAILED·서버 오류 코드) */
export async function signInWithProvider(provider: AccountProvider): Promise<void> {
  return runProviderFlow(async () => {
    if (provider === 'KAKAO') {
      await signInWithKakao();
      return;
    }
    if (provider === 'APPLE' && Platform.OS !== 'ios') {
      // Android Apple: Firebase 웹 흐름 (Custom Tab, §3.6 플래그가 켜졌을 때만 버튼이 보임)
      await signInWithPopup(getAuth(), toAppleWebProvider());
      return;
    }
    await signInWithCredential(getAuth(), (await requestProviderCredential(provider)).credential);
  });
}

/** Apple 다시 로그인 > 토큰 철회용 새 인가 코드 (iOS 계정 삭제 전) */
export async function reauthenticateWithApple(): Promise<string | undefined> {
  const user = getAuth().currentUser;
  if (user === null) throw new AppFailure(AUTH_SIGN_IN_FAILED_ERROR_CODE, '로그인 정보를 확인하지 못했어요. 다시 로그인해 주세요.');
  return runProviderFlow(async () => {
    const providerCredential = await requestProviderCredential('APPLE');
    await reauthenticateWithCredential(user, providerCredential.credential);
    return providerCredential.appleAuthorizationCode;
  });
}

/** Apple 토큰 철회 (iOS 만 동작: Firebase 가 Apple /auth/revoke 호출) */
export async function revokeAppleToken(authorizationCode: string): Promise<void> {
  await revokeToken(getAuth(), authorizationCode);
}

/** Firebase 로그아웃 + 공급자 SDK 의 선택·토큰 기억 지우기 */
export async function signOutFirebase(): Promise<void> {
  if (!isAccountSignInSupported()) return;
  // 서버가 사용자를 먼저 지운 뒤에도 불리므로 로그인 상태일 때만
  if (getAuth().currentUser !== null) await signOut(getAuth());
  await clearGoogleSignIn();
  await clearKakaoSignIn();
}

/** 서버 nonce > 카카오 창 > ID 토큰 > 서버 커스텀 토큰 > Firebase 로그인 */
async function signInWithKakao(): Promise<void> {
  const serverNonce = await requestKakaoNonce();
  const idToken = await requestKakaoIdToken(serverNonce);
  if (idToken === undefined) throw toCancelledFailure();
  await signInWithCustomToken(getAuth(), await requestKakaoCustomToken(idToken, serverNonce));
}

/** 공급자 창 > Firebase 자격 (닫으면 취소 실패) */
async function requestProviderCredential(
  provider: Exclude<AccountProvider, 'KAKAO'>,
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

/** Firebase 사용자 > 로그인 정보 (카카오는 uid 접두사, 그 밖은 첫 연결 공급자, 모르는 공급자면 로그인 안 됨으로 봄) */
function toSignedInAccount(user: User | null): SignedInAccount | undefined {
  if (user === null) return undefined;
  const createdAt = user.metadata.creationTime ?? undefined;
  if (user.uid.startsWith(KAKAO_FIREBASE_UID_PREFIX)) return { provider: 'KAKAO', createdAt };
  const provider = user.providerData.map((providerInfo: { providerId: string }) => PROVIDER_BY_FIREBASE_ID[providerInfo.providerId]).find((value): value is AccountProvider => value !== undefined);
  return provider === undefined ? undefined : { provider, createdAt };
}
