/**
 * 기기 저장 2개 (#149): 앱 설치 id(처음 읽을 때 만듦), 못 보낸 제보 보관함
 */
import { createRequestId } from '@/core/diagnostics/request-id';

import { type PendingFeedback, toPendingFeedbacks } from '../models/feedback';
import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

/** 설치 id (없으면 새 UUID 를 만들어 저장, 앱을 지우면 바뀜) */
export async function readOrCreateInstallationId(): Promise<string> {
  const storedInstallationId = await readStoredJson(
    DEVICE_STORAGE_KEYS.installationId,
    (value) => (typeof value === 'string' ? value : undefined),
    undefined,
  );
  if (storedInstallationId !== undefined) return storedInstallationId;
  const newInstallationId = createRequestId();
  await saveStoredJson(DEVICE_STORAGE_KEYS.installationId, newInstallationId);
  return newInstallationId;
}

export async function readPendingFeedbacks(): Promise<PendingFeedback[]> {
  return readStoredJson(DEVICE_STORAGE_KEYS.feedbackOutbox, toPendingFeedbacks, []);
}

export async function savePendingFeedbacks(pendingFeedbacks: PendingFeedback[]): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.feedbackOutbox, pendingFeedbacks);
}
