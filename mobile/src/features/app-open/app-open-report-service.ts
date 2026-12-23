/**
 * 앱 열림 보고 (#354): 서울 날짜마다 1번, 첫 실행 날짜·플랫폼만 전송
 * 오늘 보냄 확인 > 첫 실행 날짜 준비 > 전송 > 성공한 날짜 저장 (실패는 조용히, 다음 실행·복귀 때 다시)
 */
import * as Device from 'expo-device';

import { apiConfig } from '@/core/config/api-config';
import { toSeoulDate } from '@/core/format/seoul-date-formatter';
import { postAppOpen } from '@/data/sources/app-open-source';
import { readAppOpenDays, saveFirstOpenedOnIfAbsent, saveLastAppOpenReportedOn } from '@/data/sources/retention-day-storage';
import { toAppPlatform } from '@/features/account/app-platform';

// 보내는 중인 요청 (시작·복귀가 겹쳐도 1번만)
let pendingReport: Promise<void> | undefined;

export function reportAppOpenOncePerDay(now: Date = new Date()): Promise<void> {
  pendingReport ??= sendTodayAppOpen(toSeoulDate(now)).finally(() => {
    pendingReport = undefined;
  });
  return pendingReport;
}

async function sendTodayAppOpen(today: string): Promise<void> {
  if (isTestRunAgainstRemoteServer()) return;
  try {
    await saveFirstOpenedOnIfAbsent(today);
    const { firstOpenedOn = today, lastReportedOn } = await readAppOpenDays();
    if (lastReportedOn === today) return;
    await postAppOpen(firstOpenedOn, toAppPlatform());
    await saveLastAppOpenReportedOn(today);
  } catch {
    // 집계 실패는 앱 사용과 무관
  }
}

// 개발 빌드·시뮬레이터에서 원격(https) 서버로는 보내지 않음 (운영 집계에 시험 실행이 섞이지 않게)
function isTestRunAgainstRemoteServer(): boolean {
  return (__DEV__ || !Device.isDevice) && apiConfig.baseUrl.startsWith('https://');
}
