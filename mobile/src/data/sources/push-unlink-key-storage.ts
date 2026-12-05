/**
 * 해제 키 보안 저장 2칸 (#239): 지금 연결의 키, 아직 못 보낸 해제 대기 목록 (웹은 .web.ts)
 * 읽기 실패·모양이 틀린 값은 없는 것으로
 */
import * as SecureStore from 'expo-secure-store';

import { isObject } from '../mappers/unknown-value-guards';
import type { PushUnlinkKey } from '../models/push-unlink-key';
import { SECURE_STORAGE_KEYS } from './device-json-storage';

export async function readCurrentPushUnlinkKey(): Promise<PushUnlinkKey | undefined> {
  const value = await readSecureJson(SECURE_STORAGE_KEYS.currentPushUnlinkKey);
  return isPushUnlinkKey(value) ? value : undefined;
}

/** undefined 면 지움 */
export async function saveCurrentPushUnlinkKey(unlinkKey: PushUnlinkKey | undefined): Promise<void> {
  await saveSecureJson(SECURE_STORAGE_KEYS.currentPushUnlinkKey, unlinkKey);
}

export async function readPendingPushUnlinkKeys(): Promise<PushUnlinkKey[]> {
  const value = await readSecureJson(SECURE_STORAGE_KEYS.pendingPushUnlinkKeys);
  return Array.isArray(value) ? value.filter(isPushUnlinkKey) : [];
}

export async function savePendingPushUnlinkKeys(unlinkKeys: PushUnlinkKey[]): Promise<void> {
  await saveSecureJson(SECURE_STORAGE_KEYS.pendingPushUnlinkKeys, unlinkKeys.length === 0 ? undefined : unlinkKeys);
}

async function readSecureJson(itemName: string): Promise<unknown> {
  try {
    const text = await SecureStore.getItemAsync(itemName);
    return text === null ? undefined : JSON.parse(text);
  } catch {
    return undefined;
  }
}

async function saveSecureJson(itemName: string, value: unknown): Promise<void> {
  if (value === undefined) await SecureStore.deleteItemAsync(itemName);
  else await SecureStore.setItemAsync(itemName, JSON.stringify(value));
}

function isPushUnlinkKey(value: unknown): value is PushUnlinkKey {
  return isObject(value) && typeof value.pushToken === 'string' && typeof value.unlinkKey === 'string';
}
