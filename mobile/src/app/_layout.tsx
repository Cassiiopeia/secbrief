import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';

import { installDiagnosticCapture } from '@/core/diagnostics/install-diagnostic-capture';
import { QUERY_RETRY_DELAY_MILLISECONDS, shouldRetryQuery } from '@/core/error/app-failure';
import { SbToastHost, sbMotion, useSbFonts } from '@/design';
import { TagCatalogSyncEffect } from '@/features/catalog/use-tag-catalog';
import { DiagnosticsBreadcrumbEffect, FeedbackErrorReportProvider, FeedbackOutboxRetryEffect } from '@/features/feedback/feedback-effects';
import { NoticeModalLaunchEffect } from '@/features/notice-modal/notice-modal-launch-effect';
import { NotificationLaunchEffects } from '@/features/notifications/notification-launch-effects';

// 제보 진단 기록: console.warn·error, 전역 JS 오류 가로채기 (#149, 앱 시작 때 1번)
installDiagnosticCapture();

// 서버 상태 캐시 (앱 전체에서 하나): 조회 실패는 1번만 1초 뒤 다시 (서버 장애 때 오류 코드를 빨리 보임, #87)
const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: shouldRetryQuery, retryDelay: QUERY_RETRY_DELAY_MILLISECONDS } },
});

// 알림 받기 시트 표시 방식 (iOS·Android 시트, 웹은 겹친 화면)
const INTEREST_TAG_SHEET_OPTIONS = { presentation: 'formSheet', sheetAllowedDetents: 'fitToContents', sheetGrabberVisible: true } as const;
// 검색처럼 잠깐 들어가는 화면: 밀기 대신 짧은 교차 흐림 (#140, 지속시간은 iOS 만 적용)
const SEARCH_SCREEN_OPTIONS = { animation: 'fade', animationDuration: sbMotion.screenFadeMilliseconds } as const;

/** 앱 최상위: 글꼴 준비(기다리지 않음, #133) > 서버 상태 캐시 > 오류 신고 연결 > 화면 스택(알림 받기 시트 포함) > 알림 시작 처리 > 분류 카탈로그 동기화 > 제보 진단·보관함 > 공지 모달(첫 화면 뒤) > 알림 막대(화면 맨 위) */
export default function RootLayout() {
  useSbFonts();

  return (
    <QueryClientProvider client={queryClient}>
      <StatusBar style="auto" />
      <FeedbackErrorReportProvider>
        <Stack screenOptions={{ headerShown: false }}>
          {/* 분야·생태계 알림 받기 시트: 내용 높이만큼 아래에서 올라옴 (#128) */}
          <Stack.Screen name="interest-tag-sheet" options={INTEREST_TAG_SHEET_OPTIONS} />
          <Stack.Screen name="search" options={SEARCH_SCREEN_OPTIONS} />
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
