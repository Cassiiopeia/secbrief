/**
 * 스토어 앱 안 평점 창 (expo-store-review 는 이 파일에서만 부름, #345)
 * 창을 실제로 띄울지는 스토어가 정함 (iOS 1년 최대 3번, TestFlight 는 사용 불가)
 */
import * as StoreReview from 'expo-store-review';
import { Platform } from 'react-native';

export async function isStoreReviewAvailable(): Promise<boolean> {
  return Platform.OS !== 'web' && (await StoreReview.isAvailableAsync());
}

export async function requestStoreReview(): Promise<void> {
  await StoreReview.requestReview();
}
