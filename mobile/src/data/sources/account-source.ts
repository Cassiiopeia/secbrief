/**
 * 계정 서버 연동 (#127 §6.3, 모두 로그인 토큰 필요): 로그인, 기기 값 옮기기 답, 로그아웃, 상태, 읽음·관심 기술·받는 방식 보내기, 삭제
 */
import { toAccountSignInResult, toAccountState, toServerReadArticleIds } from '../mappers/account-mapper';
import type { AccountSignInResult, AccountState, AccountSyncedState, AppPlatform } from '../models/account';
import type { AlertDigestSettings, AlertInterests } from '../models/alert-interest';
import { INVALID_RESPONSE_ERROR_CODE, AppFailure } from '@/core/error/app-failure';
import { fetchApiData, postApiData, putApiData, sendApiRequestWithoutResponse } from './secbrief-api-client';

/** 로그인 요청: 플랫폼 + 푸시 토큰(없으면 null, 있으면 이 기기를 계정에 연결) */
export interface AccountSignInRequest {
  platform: AppPlatform;
  pushToken: string | null;
}

/** 로그인: POST /api/v1/auth/sign-in > 계정 + 지금 계정 값 (같은 계정으로 다시 불러도 됨) */
export async function signInAccount(request: AccountSignInRequest): Promise<AccountSignInResult> {
  const result = toAccountSignInResult(await postApiData<unknown>('/api/v1/auth/sign-in', request));
  if (result === undefined) throw new AppFailure(INVALID_RESPONSE_ERROR_CODE, '서버 응답을 읽지 못했어요.');
  return result;
}

/** 기기 값 옮기기 답: POST /api/v1/me/device-state-merge (값 있으면 옮기기, 없으면 옮기지 않기) > 계정 값 */
export async function answerDeviceStateMerge(deviceState: AccountSyncedState | undefined): Promise<AccountState> {
  const requestBody =
    deviceState === undefined
      ? undefined
      : {
          ...deviceState,
          savedArticles: deviceState.savedArticles.map(({ articleId, savedAt }) => ({ articleId: Number(articleId), savedAt })),
          readArticleIds: toServerReadArticleIds(deviceState.readArticleIds),
        };
  return toAccountState(await postApiData<unknown>('/api/v1/me/device-state-merge', requestBody));
}

/** 로그아웃: POST /api/v1/auth/sign-out (기기 연결만 끊음, 서버가 계정 값을 기기 행에 복사) */
export async function signOutAccount(pushToken: string | undefined): Promise<void> {
  await sendApiRequestWithoutResponse('POST', '/api/v1/auth/sign-out', { pushToken: pushToken ?? null });
}

/** 계정 상태: GET /api/v1/me/state (부를 때 서버가 마지막 접속일 갱신) */
export async function fetchAccountState(): Promise<AccountState> {
  return toAccountState(await fetchApiData<unknown>('/api/v1/me/state'));
}

/** 읽은 기사 더하기: POST /api/v1/me/read-articles (50개까지, 추가만) */
export async function postAccountReadArticles(articleIds: string[]): Promise<void> {
  await sendApiRequestWithoutResponse('POST', '/api/v1/me/read-articles', { articleIds: toServerReadArticleIds(articleIds) });
}

/** 계정 관심 기술 바꾸기: PUT /api/v1/me/interests */
export async function saveAccountInterests(interests: AlertInterests): Promise<void> {
  await putApiData<unknown>('/api/v1/me/interests', interests);
}

/** 계정 받는 방식 바꾸기: PUT /api/v1/me/digest */
export async function saveAccountDigest(digest: AlertDigestSettings): Promise<void> {
  await putApiData<unknown>('/api/v1/me/digest', digest);
}

/** 계정 삭제: DELETE /api/v1/me (계정이 없어도 204) */
export async function deleteAccount(): Promise<void> {
  await sendApiRequestWithoutResponse('DELETE', '/api/v1/me');
}
