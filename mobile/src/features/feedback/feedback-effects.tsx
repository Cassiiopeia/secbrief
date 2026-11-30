/**
 * 제보 쪽 루트 효과 (#149): 화면 이동 기록, 보관함 다시 보내기(앱 시작·앱 복귀), 오류 화면 "이 문제 알리기" 연결
 */
import { usePathname } from 'expo-router';
import { type ReactNode, useCallback, useEffect, useRef } from 'react';
import { AppState } from 'react-native';

import { recordBreadcrumb } from '@/core/diagnostics/app-diagnostic-recorder';
import { SbErrorReportProvider } from '@/design';

import { openErrorReportScreen } from './feedback-launch';
import { flushPendingFeedbacks } from './feedback-submit-service';

/** 화면 경로가 바뀔 때마다 진단 기록에 1줄 */
export function DiagnosticsBreadcrumbEffect() {
  const pathname = usePathname();
  useEffect(() => {
    recordBreadcrumb(pathname);
  }, [pathname]);
  return null;
}

/** 못 보낸 제보 다시 보내기: 처음 1번 + 앱이 다시 앞으로 올 때 */
export function FeedbackOutboxRetryEffect() {
  useEffect(() => {
    void flushPendingFeedbacks();
    const subscription = AppState.addEventListener('change', (appState) => {
      if (appState === 'active') void flushPendingFeedbacks();
    });
    return () => subscription.remove();
  }, []);
  return null;
}

/** 오류 화면 신고 연결: 지금 경로를 기억해 두었다가 에러 코드와 함께 의견 보내기를 엶 */
export function FeedbackErrorReportProvider({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const pathnameRef = useRef(pathname);
  useEffect(() => {
    pathnameRef.current = pathname;
  }, [pathname]);
  const onReportError = useCallback((errorCode: string) => {
    void openErrorReportScreen(errorCode, pathnameRef.current);
  }, []);
  return <SbErrorReportProvider onReportError={onReportError}>{children}</SbErrorReportProvider>;
}
