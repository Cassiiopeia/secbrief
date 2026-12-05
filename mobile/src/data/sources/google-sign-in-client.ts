/**
 * Google ID 토큰 받기 (#127, 네이티브 전용): Android Credential Manager, iOS Google Sign-In SDK
 * react-native-nitro-google-signin 은 이 파일에서만 import (tests/architecture)
 */
import { GoogleOneTapSignIn, isCancelledResponse, isSuccessResponse } from 'react-native-nitro-google-signin';

import { accountConfig } from '@/core/config/account-config';

let isGoogleSignInConfigured = false;

/** 사용자가 고른 Google 계정의 ID 토큰 (닫으면 undefined) */
export async function requestGoogleIdToken(): Promise<string | undefined> {
  if (!isGoogleSignInConfigured) {
    GoogleOneTapSignIn.configure({ webClientId: accountConfig.googleWebClientId });
    isGoogleSignInConfigured = true;
  }
  const response = await GoogleOneTapSignIn.presentExplicitSignIn();
  if (isCancelledResponse(response)) return undefined;
  if (!isSuccessResponse(response) || !response.data.idToken) throw new Error('google sign-in returned no id token');
  return response.data.idToken;
}

/** 이 기기의 Google 선택 기억 지우기 (다음 로그인 때 계정을 다시 고르게, 실패는 넘김) */
export async function clearGoogleSignIn(): Promise<void> {
  if (!isGoogleSignInConfigured) return;
  await GoogleOneTapSignIn.signOut().catch(() => undefined);
}
