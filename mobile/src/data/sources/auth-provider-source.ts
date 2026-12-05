import { toAccountProviders } from '../mappers/account-mapper';
import type { AccountProvider, AppPlatform } from '../models/account';
import { fetchApiData } from './secbrief-api-client';

/** 보여 줄 로그인 공급자 (#127 §3.6): GET /api/v1/auth/providers?platform= (표시 순서) */
export async function fetchSignInProviders(platform: AppPlatform): Promise<AccountProvider[]> {
  return toAccountProviders(await fetchApiData<unknown>('/api/v1/auth/providers', { platform }));
}
