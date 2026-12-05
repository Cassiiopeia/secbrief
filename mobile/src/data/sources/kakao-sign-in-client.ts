/**
 * 카카오 로그인 ID 토큰 받기 (#239, 네이티브 전용): 카카오톡 앱 전환, 없으면 카카오계정 웹 (SDK 가 고름)
 * @react-native-kakao/* 는 이 파일에서만 import (tests/architecture)
 */
import { initializeKakaoSDK } from '@react-native-kakao/core';
import { login, logout } from '@react-native-kakao/user';
import * as Crypto from 'expo-crypto';

import { accountConfig } from '@/core/config/account-config';

/** 카카오 자격: 서버 검증에 넘길 ID 토큰 + 토큰 nonce 와 비교할 원문 */
export interface KakaoSignInCredential {
  idToken: string;
  rawNonce: string;
}

// 사용자가 닫거나 동의를 거절했을 때의 SDK 오류 코드 조각 (iOS·Android 공통)
const KAKAO_CANCELLED_ERROR_CODE_PARTS = ['cancel', 'accessdenied'];

let sdkInitialization: Promise<void> | undefined;

/** 이 빌드에 카카오 네이티브 앱 키가 있는지 */
export function isKakaoSignInConfigured(): boolean {
  return accountConfig.kakaoNativeAppKey !== undefined;
}

/** 카카오 로그인 > ID 토큰 (닫으면 undefined) */
export async function requestKakaoCredential(): Promise<KakaoSignInCredential | undefined> {
  await initializeKakaoOnce();
  const rawNonce = Crypto.randomUUID();
  try {
    const token = await login({ nonce: rawNonce });
    if (!token.idToken) throw new Error('kakao sign-in returned no id token');
    return { idToken: token.idToken, rawNonce };
  } catch (error) {
    if (isKakaoCancellation(error)) return undefined;
    throw error;
  }
}

/** 이 기기의 카카오 토큰 지우기 (로그인한 적 없으면 할 일 없음, 실패는 넘김) */
export async function clearKakaoSignIn(): Promise<void> {
  if (sdkInitialization === undefined) return;
  await logout().catch(() => undefined);
}

async function initializeKakaoOnce(): Promise<void> {
  const nativeAppKey = accountConfig.kakaoNativeAppKey;
  if (nativeAppKey === undefined) throw new Error('kakao native app key missing');
  sdkInitialization ??= initializeKakaoSDK(nativeAppKey).catch((error: unknown) => {
    sdkInitialization = undefined; // (다음 시도 때 다시 초기화)
    throw error;
  });
  await sdkInitialization;
}

function isKakaoCancellation(error: unknown): boolean {
  const code = String((error as { code?: unknown }).code ?? '').toLowerCase();
  return KAKAO_CANCELLED_ERROR_CODE_PARTS.some((codePart) => code.includes(codePart));
}
