/**
 * 제보 서버 연동: 종류 목록, 접수 (multipart: report JSON 글자 + images 파일 0~3장)
 * 네이티브 파일 칸은 {uri, name, type}, 웹은 Blob (React Native FormData 와 브라우저 FormData 차이)
 */
import { Platform } from 'react-native';

import { type FeedbackCategory, type FeedbackImageAttachment, type FeedbackReportPayload, type FeedbackSubmitResult, toFeedbackCategories } from '../models/feedback';
import { fetchApiData, postMultipartApiData, readLocalFileAsBlob } from './secbrief-api-client';

// 올리기 요청 제한 시간 (30초: 사진 3장, 느린 회선)
const FEEDBACK_UPLOAD_TIMEOUT_MILLISECONDS = 30_000;
const JPEG_MIME_TYPE = 'image/jpeg';

export async function fetchFeedbackCategories(): Promise<FeedbackCategory[]> {
  return toFeedbackCategories(await fetchApiData<unknown>('/api/v1/feedback/categories'));
}

export async function submitFeedback(report: FeedbackReportPayload, images: FeedbackImageAttachment[]): Promise<FeedbackSubmitResult> {
  const formData = new FormData();
  formData.append('report', JSON.stringify(report));
  for (const [imageIndex, image] of images.entries()) {
    const fileName = `feedback-${imageIndex + 1}.jpg`;
    if (Platform.OS === 'web') {
      formData.append('images', await readLocalFileAsBlob(image.uri), fileName);
    } else {
      // React Native FormData 파일 칸 (타입 선언은 Blob 만 받음)
      formData.append('images', { uri: image.uri, name: fileName, type: JPEG_MIME_TYPE } as unknown as Blob);
    }
  }
  return postMultipartApiData<FeedbackSubmitResult>('/api/v1/feedback', formData, FEEDBACK_UPLOAD_TIMEOUT_MILLISECONDS);
}
