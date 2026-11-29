/**
 * 의견 보내기 화면을 열 때 넘기는 첨부 (메모리 1건, #149): 오류 화면에서 찍은 지금 화면 캡처
 * 주소 파라미터에 파일 주소를 싣지 않으려고 (길이·노출) 여기 둠. 화면을 열 때마다 새로 정함 (더보기에서 열면 비움)
 */
import type { FeedbackImageAttachment } from '@/data/models/feedback';

let pendingScreenCapture: FeedbackImageAttachment | undefined;

export function holdScreenCapture(screenCapture: FeedbackImageAttachment | undefined): void {
  pendingScreenCapture = screenCapture;
}

export function readHeldScreenCapture(): FeedbackImageAttachment | undefined {
  return pendingScreenCapture;
}
