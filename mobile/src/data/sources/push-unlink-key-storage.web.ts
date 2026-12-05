/** 웹은 푸시와 보안 저장소가 없음: 해제 키를 두지 않음 (#239) */
import type { PushUnlinkKey } from '../models/push-unlink-key';

export async function readCurrentPushUnlinkKey(): Promise<PushUnlinkKey | undefined> {
  return undefined;
}

export async function saveCurrentPushUnlinkKey(_unlinkKey: PushUnlinkKey | undefined): Promise<void> {}

export async function readPendingPushUnlinkKeys(): Promise<PushUnlinkKey[]> {
  return [];
}

export async function savePendingPushUnlinkKeys(_unlinkKeys: PushUnlinkKey[]): Promise<void> {}
