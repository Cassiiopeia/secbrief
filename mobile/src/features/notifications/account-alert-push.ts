/**
 * 계정 구독 알림(CVE 변경·따라간 사안)과 이 기기의 알림 권한 (#426)
 * 켜는 동작 > 권한 요청·기기 등록. 로그인 상태 동기화 > 권한 상태 다시 확인·조용한 등록
 */
import { type QueryClient, useQuery } from '@tanstack/react-query';

import { toAppFailure } from '@/core/error/app-failure';
import { recordLog } from '@/core/diagnostics/app-diagnostic-recorder';
import { getPushUnavailableReason, isPushPermissionGranted } from '@/data/sources/device-notification-client';

import { type AccountAlertPushState, registerDeviceForAccountAlerts } from './push-registration-service';

const PUSH_BLOCKED_QUERY_KEY = ['account-alert-push-blocked'] as const;

// 이번 실행에 조용한 등록이 끝났는지 (앞으로 올 때마다 다시 보내지 않음)
let isRegisteredThisRun = false;

/** 구독·따라가기를 켠 직후: 권한 요청 > 등록. 등록 실패는 다음 동기화에서 다시 (결과는 받을 수 있음으로 봄) */
export async function enableAccountAlertPush(queryClient: QueryClient): Promise<AccountAlertPushState> {
  const pushState = await registerQuietlyOnFailure(true);
  queryClient.setQueryData(PUSH_BLOCKED_QUERY_KEY, pushState === 'permissionDenied');
  return pushState;
}

/** 로그인 상태 동기화 때 (권한을 묻지 않음): 설정에서 허용하고 돌아온 경우·토큰 교체를 반영 */
export async function syncAccountAlertPush(queryClient: QueryClient): Promise<void> {
  if (!isRegisteredThisRun) await registerQuietlyOnFailure(false);
  await queryClient.invalidateQueries({ queryKey: PUSH_BLOCKED_QUERY_KEY });
}

/** 알림을 쓸 수 있는 기기인데 권한이 없는지 (안내 줄 표시용, 확인 전·알림 없는 환경은 false) */
export function useIsAccountAlertPushBlocked(): boolean {
  const blockedQuery = useQuery({
    queryKey: PUSH_BLOCKED_QUERY_KEY,
    queryFn: async () => getPushUnavailableReason() === undefined && !(await isPushPermissionGranted()),
  });
  return blockedQuery.data === true;
}

async function registerQuietlyOnFailure(shouldAskPermission: boolean): Promise<AccountAlertPushState> {
  try {
    const pushState = await registerDeviceForAccountAlerts({ shouldAskPermission });
    if (pushState === 'ready') isRegisteredThisRun = true;
    return pushState;
  } catch (error) {
    recordLog('warn', `[account alert push] register failed : ${toAppFailure(error).errorCode}`);
    return 'ready';
  }
}
