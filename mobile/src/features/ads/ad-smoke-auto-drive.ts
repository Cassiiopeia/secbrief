import { router } from 'expo-router';
import { type RefObject, useEffect, useRef } from 'react';
import { Platform } from 'react-native';

import { AD_SMOKE_LOG_MARKERS, isAdSmokeBuild } from '@/core/config/ad-config';
import type { SbVirtualListRef } from '@/design';

import { APP_ROUTES } from '../navigation/app-routes';
import { useIsRootNavigatorReady } from '../navigation/use-is-root-navigator-ready';
import { logAdSmoke } from './ad-smoke-log';

// iOS 시뮬레이터는 CI 에서 탭·스크롤 입력 수단이 없어 확인 빌드가 스스로 이동 (Android 는 스크립트가 adb 로 실제 조작)
const isAdSmokeAutoDriven = isAdSmokeBuild && Platform.OS === 'ios';
// 화면 스택 준비 뒤 소식 탭으로 가기까지 대기 (밀리초)
const NEWS_TAB_WAIT_MILLISECONDS = 3_000;
// 광고 자리 스크롤 반복 간격 (밀리초), 횟수 (광고를 불러오면 칸 높이가 바뀌어 다시 맞춤)
const AUTO_SCROLL_INTERVAL_MILLISECONDS = 3_000;
const AUTO_SCROLL_MAXIMUM_COUNT = 10;
// 광고 칸이 놓일 화면 위치 (0 맨 위 ~ 1 맨 아래)
const AD_CELL_VIEW_POSITION = 0.4;

/** 확인 빌드(iOS) 시작 이동: 화면 스택 준비 > 잠시 > 소식 탭. 그 밖의 빌드는 아무것도 안 함 */
export function AdSmokeNewsTabEffect() {
  const isNavigatorReady = useIsRootNavigatorReady();
  useEffect(() => {
    if (!isAdSmokeAutoDriven || !isNavigatorReady) return;
    const newsTabTimer = setTimeout(() => router.navigate(APP_ROUTES.news), NEWS_TAB_WAIT_MILLISECONDS);
    return () => clearTimeout(newsTabTimer);
  }, [isNavigatorReady]);
  return null;
}

/** 확인 빌드(iOS) 목록 이동: 광고 칸이 생기면 그 자리로 몇 번 스크롤 (adCellIndex 음수 = 광고 칸 없음) */
export function useAdSmokeAutoScroll<Item>(adCellIndex: number): RefObject<SbVirtualListRef<Item> | null> {
  const listRef = useRef<SbVirtualListRef<Item>>(null);
  useEffect(() => {
    if (!isAdSmokeAutoDriven || adCellIndex < 0) return;
    let scrollCount = 0;
    const scrollTimer = setInterval(() => {
      scrollCount += 1;
      logAdSmoke(AD_SMOKE_LOG_MARKERS.autoScroll, `cell ${adCellIndex}, count ${scrollCount}`);
      void listRef.current?.scrollToIndex({ index: adCellIndex, animated: false, viewPosition: AD_CELL_VIEW_POSITION });
      if (scrollCount >= AUTO_SCROLL_MAXIMUM_COUNT) clearInterval(scrollTimer);
    }, AUTO_SCROLL_INTERVAL_MILLISECONDS);
    return () => clearInterval(scrollTimer);
  }, [adCellIndex]);
  return listRef;
}
