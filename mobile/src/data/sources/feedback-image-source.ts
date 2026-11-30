/**
 * 제보 사진 준비 (#149): 갤러리에서 고르기, 긴 변 1600px JPEG 로 줄이기 (용량·업로드 시간 절약, 서버가 한 번 더 다시 인코딩)
 * 사진 보관함 권한을 따로 묻지 않음 (시스템 사진 선택기는 고른 사진만 앱에 줌)
 */
import { SaveFormat, manipulateAsync } from 'expo-image-manipulator';
import { launchImageLibraryAsync } from 'expo-image-picker';

import type { FeedbackImageAttachment } from '../models/feedback';

// 저장본 긴 변 최대 크기 (픽셀, 서버 secbrief.feedback.image-long-side-pixels 와 같게)
export const FEEDBACK_IMAGE_LONG_SIDE_PIXELS = 1600;
// JPEG 품질 (0~1)
const FEEDBACK_IMAGE_JPEG_QUALITY = 0.8;

/** 갤러리에서 남은 장수만큼 고르기 > 줄인 JPEG (고르지 않으면 빈 목록) */
export async function pickFeedbackImages(remainingImageCount: number): Promise<FeedbackImageAttachment[]> {
  if (remainingImageCount <= 0) return [];
  const pickResult = await launchImageLibraryAsync({
    mediaTypes: ['images'],
    allowsMultipleSelection: remainingImageCount > 1,
    selectionLimit: remainingImageCount,
    quality: 1,
    exif: false,
  });
  if (pickResult.canceled) return [];
  const pickedAssets = pickResult.assets.slice(0, remainingImageCount);
  return Promise.all(pickedAssets.map((asset) => shrinkFeedbackImage(asset.uri, asset.width, asset.height)));
}

/** 사진 1장 > 긴 변 1600px 이하 JPEG (작으면 크기 그대로, 형식만 JPEG) */
export async function shrinkFeedbackImage(imageUri: string, width: number, height: number): Promise<FeedbackImageAttachment> {
  const longSide = Math.max(width, height);
  const resizeActions =
    longSide > FEEDBACK_IMAGE_LONG_SIDE_PIXELS
      ? [{ resize: width >= height ? { width: FEEDBACK_IMAGE_LONG_SIDE_PIXELS } : { height: FEEDBACK_IMAGE_LONG_SIDE_PIXELS } }]
      : [];
  const shrunkImage = await manipulateAsync(imageUri, resizeActions, { compress: FEEDBACK_IMAGE_JPEG_QUALITY, format: SaveFormat.JPEG });
  return { uri: shrunkImage.uri, width: shrunkImage.width, height: shrunkImage.height };
}
