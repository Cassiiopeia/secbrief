import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { useFonts } from 'expo-font';
import { Stack } from 'expo-router';
import * as SplashScreen from 'expo-splash-screen';
import { StatusBar } from 'expo-status-bar';
import { useEffect } from 'react';

import { installDiagnosticCapture } from '@/core/diagnostics/install-diagnostic-capture';
import { QUERY_RETRY_DELAY_MILLISECONDS, shouldRetryQuery } from '@/core/error/app-failure';
import { SbToastHost, sbFontFamily } from '@/design';
import { TagCatalogSyncEffect } from '@/features/catalog/use-tag-catalog';
import { DiagnosticsBreadcrumbEffect, FeedbackErrorReportProvider, FeedbackOutboxRetryEffect } from '@/features/feedback/feedback-effects';
import { NoticeModalLaunchEffect } from '@/features/notice-modal/notice-modal-launch-effect';
import { NotificationLaunchEffects } from '@/features/notifications/notification-launch-effects';

// 글꼴을 다 불러올 때까지 시작 화면 유지
SplashScreen.preventAutoHideAsync();
// 제보 진단 기록: console.warn·error, 전역 JS 오류 가로채기 (#149, 앱 시작 때 1번)
installDiagnosticCapture();

// 서버 상태 캐시 (앱 전체에서 하나): 조회 실패는 1번만 1초 뒤 다시 (서버 장애 때 오류 코드를 빨리 보임, #87)
const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: shouldRetryQuery, retryDelay: QUERY_RETRY_DELAY_MILLISECONDS } },
});

// 알림 받기 시트 표시 방식 (iOS·Android 시트, 웹은 겹친 화면)
const INTEREST_TAG_SHEET_OPTIONS = { presentation: 'formSheet', sheetAllowedDetents: 'fitToContents', sheetGrabberVisible: true } as const;

/** 앱 최상위: 글꼴 불러오기 > 서버 상태 캐시 > 오류 신고 연결 > 화면 스택(알림 받기 시트 포함) > 알림 시작 처리 > 분류 카탈로그 동기화 > 제보 진단·보관함 > 공지 모달(첫 화면 뒤) > 알림 막대(화면 맨 위) */
export default function RootLayout() {
  const [areFontsLoaded, fontError] = useFonts({
    [sbFontFamily.sansRegular]: require('@/assets/fonts/Pretendard-Regular.ttf'),
    [sbFontFamily.sansMedium]: require('@/assets/fonts/Pretendard-Medium.ttf'),
    [sbFontFamily.sansSemiBold]: require('@/assets/fonts/Pretendard-SemiBold.ttf'),
    [sbFontFamily.sansBold]: require('@/assets/fonts/Pretendard-Bold.ttf'),
    [sbFontFamily.sansExtraBold]: require('@/assets/fonts/Pretendard-ExtraBold.otf'),
    [sbFontFamily.monoRegular]: require('@/assets/fonts/D2Coding-Regular.ttf'),
    [sbFontFamily.monoBold]: require('@/assets/fonts/D2Coding-Bold.ttf'),
  });
  // 글꼴 불러오기에 실패해도 기본 글꼴로 화면은 연다
  const isReady = areFontsLoaded || fontError !== null;

  useEffect(() => {
    if (isReady) SplashScreen.hideAsync();
  }, [isReady]);

  if (!isReady) return null;

  return (
    <QueryClientProvider client={queryClient}>
      <StatusBar style="auto" />
      <FeedbackErrorReportProvider>
        <Stack screenOptions={{ headerShown: false }}>
          {/* 분야·생태계 알림 받기 시트: 내용 높이만큼 아래에서 올라옴 (#128) */}
          <Stack.Screen name="interest-tag-sheet" options={INTEREST_TAG_SHEET_OPTIONS} />
        </Stack>
      </FeedbackErrorReportProvider>
      <NotificationLaunchEffects />
      <TagCatalogSyncEffect />
      <DiagnosticsBreadcrumbEffect />
      <FeedbackOutboxRetryEffect />
      <NoticeModalLaunchEffect />
      <SbToastHost />
    </QueryClientProvider>
  );
}
