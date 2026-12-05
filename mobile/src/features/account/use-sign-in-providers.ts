import { useQuery } from '@tanstack/react-query';

import type { AccountProvider } from '@/data/models/account';
import { fetchSignInProviders } from '@/data/sources/auth-provider-source';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { toAppPlatform } from './app-platform';
import { toDefaultSignInProviders } from './sign-in-provider-defaults';

// React Query 캐시 키: 보여 줄 로그인 공급자 (앱 실행 동안만 기억)
const SIGN_IN_PROVIDERS_QUERY_KEY = ['auth-providers'] as const;

/** 로그인 시트에 보일 공급자 (서버 순서, 받기 전·실패·빈 목록이면 플랫폼 기본값). 시트를 열 때만 물음 */
export function useSignInProviders(isEnabled: boolean): AccountProvider[] {
  const platform = toAppPlatform();
  const providersQuery = useQuery({
    queryKey: SIGN_IN_PROVIDERS_QUERY_KEY,
    queryFn: () => fetchSignInProviders(platform),
    staleTime: QUERY_STALE_MILLISECONDS.manual,
    enabled: isEnabled,
    retry: false,
  });
  const providers = providersQuery.data;
  return providers === undefined || providers.length === 0 ? toDefaultSignInProviders(platform) : providers;
}
