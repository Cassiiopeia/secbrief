/**
 * 계정 삭제 순서 (#127 §5): 같은 공급자로 다시 로그인 > (iOS Apple) 토큰 철회 > 서버 삭제 > Firebase 사용자 삭제
 * 서버 데이터를 먼저 지움. 철회 실패는 삭제를 막지 않음 (ACCOUNT_APPLE_REVOKE_FAILED 로 셈)
 * Firebase 삭제만 실패하면 AUTH_PROVIDER_DELETE_FAILED: 다시 누르면 Firebase 삭제만 (서버 삭제는 계정이 없어도 204)
 */
import { AUTH_PROVIDER_DELETE_FAILED_ERROR_CODE, AppFailure } from '@/core/error/app-failure';
import type { AccountProvider, AppPlatform } from '@/data/models/account';

/** 삭제에 쓰는 바깥 호출 (테스트에서 바꿔 끼움) */
export interface AccountDeletionClients {
  reauthenticateWithProvider: (provider: AccountProvider) => Promise<{ appleAuthorizationCode?: string }>;
  revokeAppleToken: (authorizationCode: string) => Promise<void>;
  deleteServerAccount: () => Promise<void>;
  deleteFirebaseUser: () => Promise<void>;
  /** 철회 실패 1건 세기 (실패는 넘김) */
  reportAppleRevokeFailed: () => void;
}

/** 삭제 결과: Android 에서 Apple 계정을 지웠으면 Apple ID 설정에서 연결을 끊는 안내가 필요 */
export interface AccountDeletionResult {
  isAppleDisconnectGuideNeeded: boolean;
}

/** 처음 삭제: 다시 로그인부터 (다시 로그인 취소·실패면 아무것도 지우지 않고 그 실패를 던짐) */
export async function deleteAccountWithReauthentication(
  provider: AccountProvider,
  platform: AppPlatform,
  clients: AccountDeletionClients,
): Promise<AccountDeletionResult> {
  const { appleAuthorizationCode } = await clients.reauthenticateWithProvider(provider);
  if (provider === 'APPLE' && platform === 'IOS') await revokeAppleTokenOrReport(appleAuthorizationCode, clients);
  await clients.deleteServerAccount();
  await deleteFirebaseUserOrFail(clients);
  return { isAppleDisconnectGuideNeeded: provider === 'APPLE' && platform !== 'IOS' };
}

/** 다시 시도: 서버는 이미 지웠으므로 Firebase 사용자 삭제만 */
export async function retryFirebaseUserDeletion(provider: AccountProvider, platform: AppPlatform, clients: AccountDeletionClients): Promise<AccountDeletionResult> {
  await deleteFirebaseUserOrFail(clients);
  return { isAppleDisconnectGuideNeeded: provider === 'APPLE' && platform !== 'IOS' };
}

async function revokeAppleTokenOrReport(authorizationCode: string | undefined, clients: AccountDeletionClients): Promise<void> {
  try {
    if (authorizationCode === undefined) throw new Error('apple authorization code missing');
    await clients.revokeAppleToken(authorizationCode);
  } catch {
    clients.reportAppleRevokeFailed();
  }
}

async function deleteFirebaseUserOrFail(clients: AccountDeletionClients): Promise<void> {
  try {
    await clients.deleteFirebaseUser();
  } catch {
    throw new AppFailure(AUTH_PROVIDER_DELETE_FAILED_ERROR_CODE, '계정 정리를 마치지 못했어요. 다시 시도해 주세요.');
  }
}
