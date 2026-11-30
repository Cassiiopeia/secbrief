import { AppFailure, PUSH_TOKEN_ERROR_CODE } from '@/core/error/app-failure';
import type { PaperDigestSettings } from '@/data/models/paper-digest-settings';
import {
  ensureUrgentAlertChannel,
  fetchExpoPushToken,
  getPushPlatform,
  getPushUnavailableReason,
  isPushPermissionGranted,
} from '@/data/sources/device-notification-client';
import { getDeviceTimeZone } from '@/data/sources/device-time-zone';
import { saveStoredPaperDigestSettings } from '@/data/sources/paper-digest-storage';
import { savePaperDigestSettings } from '@/data/sources/paper-source';

import { ensurePushPermission } from '../notifications/push-registration-service';

/** 저장 결과: 설정 + 어디까지 저장했는지 (saved 서버까지, deviceOnly 알림을 못 쓰는 기기라 기기에만) */
export interface PaperDigestSaveResult {
  settings: PaperDigestSettings;
  outcome: 'saved' | 'deviceOnly';
}

/**
 * 논문 묶음 알림 저장 (#193): 사용 가능 확인 > 채널 > 권한(켤 때만 요청) > 토큰 > 서버 PUT > 서버 값을 기기에 저장
 * 기기에만 저장 2가지: 알림을 못 쓰는 기기(웹·시뮬레이터), 권한 없는 기기의 끄기 (서버에 보낼 토큰 없음)
 * 서버 실패는 AppFailure 로 던지고 기기 저장은 건드리지 않음 (서버와 기기 값이 어긋나지 않게)
 */
export async function savePaperDigest(settings: PaperDigestSettings): Promise<PaperDigestSaveResult> {
  if (getPushUnavailableReason() !== undefined) return saveOnDevice(settings);
  await ensureUrgentAlertChannel();
  if (settings.cadence === 'OFF' && !(await isPushPermissionGranted())) return saveOnDevice(settings);
  if (settings.cadence === 'WEEKLY') await ensurePushPermission();
  const pushToken = await fetchExpoPushToken().catch(() => {
    throw new AppFailure(PUSH_TOKEN_ERROR_CODE, '알림을 준비하지 못했어요. 잠시 후 다시 시도해 주세요.');
  });
  const saved = await savePaperDigestSettings({ ...settings, pushToken, platform: getPushPlatform(), timeZone: getDeviceTimeZone() });
  await saveStoredPaperDigestSettings(saved.settings);
  return { settings: saved.settings, outcome: 'saved' };
}

async function saveOnDevice(settings: PaperDigestSettings): Promise<PaperDigestSaveResult> {
  await saveStoredPaperDigestSettings(settings);
  return { settings, outcome: 'deviceOnly' };
}
