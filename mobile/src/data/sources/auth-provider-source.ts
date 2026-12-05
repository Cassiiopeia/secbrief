import { INVALID_RESPONSE_ERROR_CODE, AppFailure } from '@/core/error/app-failure';

import { toSignInOptions } from '../mappers/account-mapper';
import type { AppPlatform, SignInOptions } from '../models/account';
import { fetchApiData, postApiData } from './secbrief-api-client';

/** 로그인 선택지 (#127 §3.6): GET /api/v1/auth/providers?platform= */
export async function fetchSignInOptions(platform: AppPlatform): Promise<SignInOptions> {
  return toSignInOptions(await fetchApiData<unknown>('/api/v1/auth/providers', { platform }));
}

/** 카카오 ID 토큰 > Firebase 커스텀 토큰: POST /api/v1/auth/kakao/firebase-token */
export async function requestKakaoCustomToken(idToken: string, rawNonce: string): Promise<string> {
  const response = await postApiData<{ customToken?: unknown } | undefined>('/api/v1/auth/kakao/firebase-token', { idToken, rawNonce });
  if (typeof response?.customToken !== 'string') throw new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
  return response.customToken;
}
