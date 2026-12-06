import { AppFailure, INVALID_RESPONSE_ERROR_CODE } from '@/core/error/app-failure';

import { isObject } from '../mappers/unknown-value-guards';
import { fetchApiData } from './secbrief-api-client';

const REPORT_PATH = '/api/v1/weekly-security-report';

export async function fetchCurrentWeeklySecurityReport(): Promise<{ shareUrl: string; hasEntries: boolean }> {
  const data = await fetchApiData<unknown>(REPORT_PATH);
  if (!isObject(data) || typeof data.shareUrl !== 'string' || !/^https?:\/\//i.test(data.shareUrl) || !Array.isArray(data.entries)) {
    throw new AppFailure(INVALID_RESPONSE_ERROR_CODE, '주간 리포트를 읽지 못했어요.');
  }
  return { shareUrl: data.shareUrl, hasEntries: data.entries.length > 0 };
}
