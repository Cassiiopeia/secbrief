/**
 * 지금 화면 캡처 (웹): 지원하지 않음 > undefined (웹은 화면 캡처 라이브러리를 묶지 않음, 갤러리로 붙임)
 */
import type { FeedbackImageAttachment } from '../models/feedback';

export async function captureCurrentScreen(): Promise<FeedbackImageAttachment | undefined> {
  return undefined;
}
