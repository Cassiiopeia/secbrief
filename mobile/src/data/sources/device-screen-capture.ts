/**
 * 지금 화면 캡처 (iOS·Android, #149): 오류 화면에서 "이 문제 알리기"를 누른 순간의 화면 > JPEG 임시 파일
 * 웹은 device-screen-capture.web.ts (캡처 없음)
 */
import { Dimensions, PixelRatio } from 'react-native';
import { captureScreen } from 'react-native-view-shot';

import type { FeedbackImageAttachment } from '../models/feedback';
import { shrinkFeedbackImage } from './feedback-image-source';

// 캡처 JPEG 품질 (0~1, 줄이기에서 한 번 더 압축)
const SCREEN_CAPTURE_QUALITY = 0.9;

/** 지금 화면 > 줄인 JPEG (캡처할 수 없으면 undefined: 제보는 사진 없이 열림) */
export async function captureCurrentScreen(): Promise<FeedbackImageAttachment | undefined> {
  try {
    const capturedUri = await captureScreen({ format: 'jpg', quality: SCREEN_CAPTURE_QUALITY, result: 'tmpfile' });
    // 캡처는 화면 픽셀 크기 (논리 크기 x 배율)
    const screenSize = Dimensions.get('screen');
    const pixelRatio = PixelRatio.get();
    return await shrinkFeedbackImage(capturedUri, screenSize.width * pixelRatio, screenSize.height * pixelRatio);
  } catch {
    return undefined;
  }
}
