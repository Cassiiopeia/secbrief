import type { AppPlatform } from '../models/account';
import { sendApiRequestWithoutResponse } from './secbrief-api-client';

/** 앱 열림 1번 보고 (#127 재방문 코호트): POST /api/v1/app-opens (식별값 없음, 첫 실행 서울 날짜·플랫폼만) */
export async function postAppOpen(firstOpenedOn: string, platform: AppPlatform): Promise<void> {
  await sendApiRequestWithoutResponse('POST', '/api/v1/app-opens', { firstOpenedOn, platform });
}
