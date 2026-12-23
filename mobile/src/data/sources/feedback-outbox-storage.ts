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

// 보관함 바꾸기는 한 번에 하나씩 (읽기와 쓰기 사이에 다른 쓰기가 끼면 항목이 사라짐)
let outboxWriteQueue: Promise<void> = Promise.resolve();

/** 지금 보관함을 읽어 > 바꾼 목록 저장 */
export function updatePendingFeedbacks(toNextPendingFeedbacks: (latest: PendingFeedback[]) => PendingFeedback[]): Promise<void> {
  const write = outboxWriteQueue.then(async () => {
    await saveStoredJson(DEVICE_STORAGE_KEYS.feedbackOutbox, toNextPendingFeedbacks(await readPendingFeedbacks()));
  });
  outboxWriteQueue = write.catch(() => undefined); // (실패해도 다음 쓰기는 진행)
  return write;
}
