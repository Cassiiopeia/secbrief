import { useQuery } from '@tanstack/react-query';

import { fetchAccountState } from '@/data/sources/account-source';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { ACCOUNT_STATE_QUERY_KEY } from './account-query-keys';
import { useCanReadServerAccount } from './account-session';

/** 계정 상태 조회 (프로필 숫자·알림 켬, 계정 삭제 확인의 개수). 로그아웃이면 부르지 않음 */
export function useAccountSummary() {
  const canReadServerAccount = useCanReadServerAccount();
  return useQuery({ queryKey: ACCOUNT_STATE_QUERY_KEY, queryFn: fetchAccountState, staleTime: QUERY_STALE_MILLISECONDS.live, enabled: canReadServerAccount });
}
