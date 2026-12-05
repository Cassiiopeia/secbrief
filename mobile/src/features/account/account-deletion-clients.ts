import type { QueryClient } from '@tanstack/react-query';

import { deleteAccount } from '@/data/sources/account-source';
import { reauthenticateWithApple, revokeAppleToken } from '@/data/sources/firebase-auth-client';
import { sendUsageEvent } from '@/data/sources/usage-event-source';

import type { AccountDeletionClients } from './account-deletion-flow';
import { endSignedInDeviceState } from './account-sign-in-service';
import { rememberLastSignInProvider } from './use-sign-in-options';

/** 계정 삭제 순서에 넣는 실제 호출 */
export function toAccountDeletionClients(queryClient: QueryClient): AccountDeletionClients {
  return {
    reauthenticateWithApple,
    revokeAppleToken,
    deleteServerAccount: deleteAccount,
    endSignedInDeviceState: () => endSignedInDeviceState(queryClient),
    forgetLastSignInProvider: () => rememberLastSignInProvider(queryClient, undefined),
    reportAppleRevokeFailed: () => sendUsageEvent('ACCOUNT_APPLE_REVOKE_FAILED'),
  };
}
