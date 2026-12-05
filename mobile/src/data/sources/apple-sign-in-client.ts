/**
 * Apple 로그인 자격 받기 (#127, iOS 전용): 이름·이메일 요청 없음, nonce 는 SHA-256 으로 넘기고 원문은 Firebase 에
 * expo-apple-authentication·expo-crypto 는 이 파일에서만 import (tests/architecture)
 */
import * as AppleAuthentication from 'expo-apple-authentication';
import * as Crypto from 'expo-crypto';

/** Apple 자격: Firebase 로 넘길 identity token + nonce 원문, 토큰 철회용 1회용 인가 코드 */
export interface AppleSignInCredential {
  identityToken: string;
  rawNonce: string;
  authorizationCode?: string;
}

// 사용자가 Apple 시트를 닫았을 때의 오류 코드 (expo-apple-authentication)
const APPLE_SIGN_IN_CANCELED_CODE = 'ERR_REQUEST_CANCELED';

/** Apple 로그인 시트 > 자격 (닫으면 undefined) */
export async function requestAppleCredential(): Promise<AppleSignInCredential | undefined> {
  const rawNonce = Crypto.randomUUID();
  const hashedNonce = await Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, rawNonce);
  try {
    const credential = await AppleAuthentication.signInAsync({ requestedScopes: [], nonce: hashedNonce });
    if (!credential.identityToken) throw new Error('apple sign-in returned no identity token');
    return { identityToken: credential.identityToken, rawNonce, authorizationCode: credential.authorizationCode ?? undefined };
  } catch (error) {
    if ((error as { code?: unknown }).code === APPLE_SIGN_IN_CANCELED_CODE) return undefined;
    throw error;
  }
}
