/**
 * 계정 삭제 순서 (#127 §5, #239 설계 §12): (iOS Apple) 다시 로그인 > 토큰 철회 > 서버 삭제 > 로그아웃 > 최근 로그인 지움
 * Firebase 사용자 삭제·카카오 연결 끊기는 서버가 함. 철회 실패는 삭제를 막지 않음 (ACCOUNT_APPLE_REVOKE_FAILED 로 셈)
 */
import type { AccountProvider, AppPlatform } from '@/data/models/account';

/** 삭제에 쓰는 바깥 호출 (테스트에서 바꿔 끼움) */
export interface AccountDeletionClients {
  reauthenticateWithApple: () => Promise<string | undefined>;
  revokeAppleToken: (authorizationCode: string) => Promise<void>;
  deleteServerAccount: () => Promise<void>;
  /** Firebase 로그아웃 + 보관한 기기 값 되돌리기 */
  endSignedInDeviceState: () => Promise<void>;
  forgetLastSignInProvider: () => Promise<void>;
  /** 철회 실패 1건 세기 (실패는 넘김) */
  reportAppleRevokeFailed: () => void;
}

/** 삭제 결과: Android 에서 Apple 계정을 지웠으면 Apple ID 설정에서 연결을 끊는 안내가 필요 */
export interface AccountDeletionResult {
  isAppleDisconnectGuideNeeded: boolean;
}

/** 계정 삭제 (다시 로그인 취소·서버 삭제 실패면 그 실패를 던짐, 서버 삭제 뒤의 기기 정리 실패는 넘김) */
export async function deleteSignedInAccount(
  provider: AccountProvider,
  platform: AppPlatform,
  clients: AccountDeletionClients,
): Promise<AccountDeletionResult> {
  if (provider === 'APPLE' && platform === 'IOS') await revokeAppleTokenOrReport(await clients.reauthenticateWithApple(), clients);
  await clients.deleteServerAccount();
  await clients.endSignedInDeviceState().catch(() => undefined);
  await clients.forgetLastSignInProvider().catch(() => undefined);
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
