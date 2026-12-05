import { type QueryClient, useQuery } from '@tanstack/react-query';

import type { AccountProvider, SignInOptions } from '@/data/models/account';
import { readLastSignInProvider, saveLastSignInProvider } from '@/data/sources/account-device-storage';
import { fetchSignInOptions } from '@/data/sources/auth-provider-source';
import { isSignInProviderAvailable } from '@/data/sources/firebase-auth-client';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { canUseAccountSignIn, useSignedInAccount } from './account-session';
import { toAppPlatform } from './app-platform';

// React Query 캐시 키 2개: 로그인 선택지(앱 실행 동안만 기억), 최근 로그인 공급자
const SIGN_IN_OPTIONS_QUERY_KEY = ['auth-providers'] as const;
const LAST_SIGN_IN_PROVIDER_QUERY_KEY = ['last-sign-in-provider'] as const;
// 받기 전·실패: 계정 기능을 닫은 것으로 봄 (서버가 열었을 때만 보임)
const CLOSED_SIGN_IN_OPTIONS: SignInOptions = { providers: [], isAccountFeatureEnabled: false };

/** 로그인 선택지: 서버 순서 중 이 빌드에서 쓸 수 있는 공급자 */
export function useSignInOptions(): SignInOptions {
  const optionsQuery = useQuery({
    queryKey: SIGN_IN_OPTIONS_QUERY_KEY,
    queryFn: () => fetchSignInOptions(toAppPlatform()),
    staleTime: QUERY_STALE_MILLISECONDS.manual,
    enabled: canUseAccountSignIn(),
  });
  const options = optionsQuery.data ?? CLOSED_SIGN_IN_OPTIONS;
  return { ...options, providers: options.providers.filter(isSignInProviderAvailable) };
}

/** 저장·좋아요·관심 버튼과 로그인 구역을 보일지: 이미 로그인했거나, 서버가 계정 기능을 열었고 누를 공급자가 있음 */
export function useIsAccountFeatureAvailable(): boolean {
  const isSignedIn = useSignedInAccount() !== undefined;
  const { isAccountFeatureEnabled, providers } = useSignInOptions();
  return isSignedIn || (isAccountFeatureEnabled && providers.length > 0);
}

/** 최근 로그인 공급자 저장(undefined 면 지움: 계정 삭제) + 화면 캐시 */
export async function rememberLastSignInProvider(queryClient: QueryClient, provider: AccountProvider | undefined): Promise<void> {
  await saveLastSignInProvider(provider);
  queryClient.setQueryData(LAST_SIGN_IN_PROVIDER_QUERY_KEY, provider ?? null);
}

/** 이 기기에서 마지막으로 로그인한 공급자 (없으면 undefined) */
export function useLastSignInProvider(isEnabled: boolean): AccountProvider | undefined {
  const providerQuery = useQuery({
    queryKey: LAST_SIGN_IN_PROVIDER_QUERY_KEY,
    queryFn: async () => (await readLastSignInProvider()) ?? null,
    staleTime: QUERY_STALE_MILLISECONDS.manual,
    enabled: isEnabled,
  });
  return providerQuery.data ?? undefined;
}
