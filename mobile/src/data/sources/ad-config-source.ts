import { fetchApiData } from './secbrief-api-client';

/** 앱 광고 설정 (관리자 설정 AD_ENABLED, #231) */
export interface AdConfig {
  isAdEnabled: boolean;
}

/** 광고 설정 조회: GET /api/v1/ads/config (모양이 다르면 꺼짐으로) */
export async function fetchAdConfig(): Promise<AdConfig> {
  const response = await fetchApiData<{ isAdEnabled?: unknown }>('/api/v1/ads/config');
  return { isAdEnabled: response.isAdEnabled === true };
}
