import { INVALID_RESPONSE_ERROR_CODE, AppFailure } from '@/core/error/app-failure';

import { toSignInOptions } from '../mappers/account-mapper';
import type { AppPlatform, SignInOptions } from '../models/account';
import { fetchApiData, postApiData } from './secbrief-api-client';

/** 로그인 선택지 (#127 §3.6): GET /api/v1/auth/providers?platform= */
export async function fetchSignInOptions(platform: AppPlatform): Promise<SignInOptions> {
  return toSignInOptions(await fetchApiData<unknown>('/api/v1/auth/providers', { platform }));
}

/** 카카오 로그인에 넣을 1회용 nonce: POST /api/v1/auth/kakao/nonce */
export async function requestKakaoNonce(): Promise<string> {
  const response = await postApiData<{ nonce?: unknown } | undefined>('/api/v1/auth/kakao/nonce', {});
  if (typeof response?.nonce !== 'string') throw toInvalidResponseFailure();
  return response.nonce;
}

/** 카카오 ID 토큰 > Firebase 커스텀 토큰: POST /api/v1/auth/kakao/firebase-token */
export async function requestKakaoCustomToken(idToken: string, rawNonce: string): Promise<string> {
  const response = await postApiData<{ customToken?: unknown } | undefined>('/api/v1/auth/kakao/firebase-token', { idToken, rawNonce });
  if (typeof response?.customToken !== 'string') throw toInvalidResponseFailure();
  return response.customToken;
}

function toInvalidResponseFailure(): AppFailure {
  return new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
}
