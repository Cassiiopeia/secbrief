import { QueryClientProvider } from '@tanstack/react-query';
import { Stack } from 'expo-router';
import { StatusBar } from 'expo-status-bar';
import { StyleSheet } from 'react-native';
import { GestureHandlerRootView } from 'react-native-gesture-handler';

import { installDiagnosticCapture } from '@/core/diagnostics/install-diagnostic-capture';
import { SbToastHost, sbMotion, useSbFonts } from '@/design';
import { AccountStateSyncEffect } from '@/features/account/account-state-sync-effect';
import { DeviceStateMoveSheetHost } from '@/features/account/device-state-move-sheet-host';
import { LoginSheetHost } from '@/features/account/login-sheet-host';
import { AdLaunchEffect } from '@/features/ads/ad-launch-effect';
import { AppOpenReportEffect } from '@/features/app-open/app-open-report-effect';
import { TagCatalogSyncEffect } from '@/features/catalog/use-tag-catalog';
import { DiagnosticsBreadcrumbEffect, FeedbackErrorReportProvider, FeedbackOutboxRetryEffect } from '@/features/feedback/feedback-effects';
import { NoticeModalLaunchEffect } from '@/features/notice-modal/notice-modal-launch-effect';
import { NotificationLaunchEffects } from '@/features/notifications/notification-launch-effects';
import { createAppQueryClient } from '@/features/query/query-cache-policy';
import { StoreReviewEffect } from '@/features/store-review/store-review-effect';

// 제보 진단 기록: console.warn·error, 전역 JS 오류 가로채기 (#149, 앱 시작 때 1번)
installDiagnosticCapture();

// 서버 상태 캐시 (앱 전체에서 하나, 정책은 features/query/query-cache-policy)
const queryClient = createAppQueryClient();

// 알림 받기 시트 표시 방식 (iOS·Android 시트, 웹은 겹친 화면)
const INTEREST_TAG_SHEET_OPTIONS = { presentation: 'formSheet', sheetAllowedDetents: 'fitToContents', sheetGrabberVisible: true } as const;
// 검색처럼 잠깐 들어가는 화면: 밀기 대신 짧은 교차 흐림 (#140, 지속시간은 iOS 만 적용)
const SEARCH_SCREEN_OPTIONS = { animation: 'fade', animationDuration: sbMotion.screenFadeMilliseconds } as const;

/** 앱 최상위: 글꼴 준비(기다리지 않음, #133) > 서버 상태 캐시 > 오류 신고 연결 > 화면 스택(알림 받기 시트 포함) > 알림 시작 처리 > 분류 카탈로그 동기화 > 계정 세션·동기화 > 제보 진단·보관함 > 공지 모달(첫 화면 뒤) > 광고 준비(서버 스위치 켜짐일 때만 동의·SDK 시작, #231) > 스토어 평점 요청(#345) > 앱 열림 하루 1번 보고(#354) > 로그인·옮기기 시트 > 알림 막대(화면 맨 위) */
export default function RootLayout() {
  useSbFonts();

  return (
    <GestureHandlerRootView style={styles.root}>
      <QueryClientProvider client={queryClient}>
        <StatusBar style="auto" />
        <FeedbackErrorReportProvider>
          <Stack screenOptions={{ headerShown: false }}>
            {/* 분야·생태계 알림 받기 시트: 내용 높이만큼 아래에서 올라옴 (#128) */}
            <Stack.Screen name="interest-tag-sheet" options={INTEREST_TAG_SHEET_OPTIONS} />
            <Stack.Screen name="search" options={SEARCH_SCREEN_OPTIONS} />
          </Stack>
        </FeedbackErrorReportProvider>
        <AccountStateSyncEffect />
        <NotificationLaunchEffects />
        <TagCatalogSyncEffect />
        <DiagnosticsBreadcrumbEffect />
        <FeedbackOutboxRetryEffect />
        <NoticeModalLaunchEffect />
        <AdLaunchEffect />
        <StoreReviewEffect />
        <AppOpenReportEffect />
        <LoginSheetHost />
        <DeviceStateMoveSheetHost />
        <SbToastHost />
      </QueryClientProvider>
    </GestureHandlerRootView>
  );
}

// 밀기 동작(알림함 행)이 받는 뿌리 (#308)
const styles = StyleSheet.create({ root: { flex: 1 } });
