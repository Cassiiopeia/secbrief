import { useQuery } from '@tanstack/react-query';
import { useEffect } from 'react';
import { Platform } from 'react-native';

import { AD_SMOKE_LOG_MARKERS, isAdSmokeBuild } from '@/core/config/ad-config';
import { fetchAdConfig } from '@/data/sources/ad-config-source';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { setAdReadiness } from './ad-readiness-store';
import { prepareAdSdk } from './ad-sdk';
import { AdSmokeNewsTabEffect } from './ad-smoke-auto-drive';
import { logAdSmoke } from './ad-smoke-log';

// React Query 캐시 키: 앱 광고 설정
export const AD_CONFIG_QUERY_KEY = ['ad-config'] as const;
// 광고를 쓰는 플랫폼 (웹은 광고 없음)
const AD_PLATFORMS: readonly string[] = ['android', 'ios'];

/**
 * 앱 시작 때 광고 준비 (#231): 서버 광고 스위치 조회 > 켜져 있을 때만 동의·추적 묻기·SDK 시작 > 준비 상태 저장
 * 조회·동의·시작 실패는 광고 없이 넘김 (앱 시작을 막지 않음). 한 실행에 1번
 * 광고 경로 확인 빌드는 서버 스위치와 무관하게 켬
 */
export function AdLaunchEffect() {
  const isAdPlatform = AD_PLATFORMS.includes(Platform.OS);
  const adConfigQuery = useQuery({ queryKey: AD_CONFIG_QUERY_KEY, queryFn: fetchAdConfig, enabled: isAdPlatform, staleTime: QUERY_STALE_MILLISECONDS.reference });
  const isAdEnabled = isAdPlatform && (isAdSmokeBuild || adConfigQuery.data?.isAdEnabled === true);

  useEffect(() => {
    logAdSmoke(AD_SMOKE_LOG_MARKERS.buildStarted, Platform.OS);
  }, []);

  useEffect(() => {
    if (!isAdEnabled) return;
    let isCancelled = false;
    prepareAdSdk()
      .then((readiness) => {
        if (!isCancelled) setAdReadiness(readiness);
      })
      .catch((error: unknown) => {
        console.warn('[ads] prepare failed', error);
        logAdSmoke(AD_SMOKE_LOG_MARKERS.prepareFailed, error);
      });
    return () => {
      isCancelled = true;
    };
  }, [isAdEnabled]);

  return isAdSmokeBuild ? <AdSmokeNewsTabEffect /> : null;
}
