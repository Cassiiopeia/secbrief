/**
 * 의견 보내기 화면 열기 (#149): 더보기에서 (첨부 없이), 오류 화면에서 (지금 화면 캡처 > 에러 코드·화면 경로와 함께)
 */
import { router } from 'expo-router';

import { captureCurrentScreen } from '@/data/sources/device-screen-capture';

import { toFeedbackRoute } from '../navigation/app-routes';
import { holdScreenCapture } from './feedback-attachment-store';

export function openFeedbackScreen(): void {
  holdScreenCapture(undefined);
  router.push(toFeedbackRoute());
}

/** 오류 화면 "이 문제 알리기": 화면이 바뀌기 전에 캡처 > 에러 코드·지금 경로를 붙여 엶 */
export async function openErrorReportScreen(errorCode: string, screenPath: string): Promise<void> {
  holdScreenCapture(await captureCurrentScreen());
  router.push(toFeedbackRoute(errorCode, screenPath));
}
