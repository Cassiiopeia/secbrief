/**
 * 푸시 기기 계정 연결 해제 (#239): 해제 키 기억 > 로그아웃 때 대기 목록으로 > 서버에 보냄 > 성공하면 폐기 (서버는 틀린 키에도 성공 응답)
 * 실패(오프라인·429·서버 장애)는 남겨 두고 다음 앱 실행·기기 등록·로그인 전에 다시. 어느 함수도 실패를 던지지 않음
 */
import type { PushUnlinkKey } from '@/data/models/push-unlink-key';
import { unlinkPushDevice } from '@/data/sources/push-device-source';
import {
  readCurrentPushUnlinkKey,
  readPendingPushUnlinkKeys,
  saveCurrentPushUnlinkKey,
  savePendingPushUnlinkKeys,
} from '@/data/sources/push-unlink-key-storage';

// 해제 대기 최대 개수 (보안 저장 값 크기 제한, 넘으면 오래된 것부터 버림)
const MAXIMUM_PENDING_UNLINK_COUNT = 5;

/** 서버가 해제 키를 내줬으면 지금 연결의 키로 저장 */
export async function rememberPushUnlinkKey(pushToken: string, unlinkKey: string | undefined): Promise<void> {
  if (unlinkKey === undefined) return;
  await saveCurrentPushUnlinkKey({ pushToken, unlinkKey }).catch(() => undefined);
}

/** 지금 연결의 키 > 해제 대기 목록 (대기에 먼저 넣고 지움: 중간에 꺼져도 남게) */
export async function queueCurrentPushUnlink(): Promise<void> {
  try {
    const currentUnlinkKey = await readCurrentPushUnlinkKey();
    if (currentUnlinkKey === undefined) return;
    const otherUnlinkKeys = (await readPendingPushUnlinkKeys()).filter((pending) => pending.pushToken !== currentUnlinkKey.pushToken);
    await savePendingPushUnlinkKeys([...otherUnlinkKeys, currentUnlinkKey].slice(-MAXIMUM_PENDING_UNLINK_COUNT));
    await saveCurrentPushUnlinkKey(undefined);
  } catch {
    // 저장 실패면 지금 키가 남아 다음 로그아웃 때 다시
  }
}

/** 계정이 없어짐 (서버가 이미 연결을 풂): 지금 키 폐기 */
export async function forgetCurrentPushUnlinkKey(): Promise<void> {
  await saveCurrentPushUnlinkKey(undefined).catch(() => undefined);
}

/** 해제 대기 보내기 (하나씩) */
export async function sendPendingPushUnlinks(): Promise<void> {
  try {
    for (const pendingUnlinkKey of await readPendingPushUnlinkKeys()) {
      if (await isUnlinkSent(pendingUnlinkKey)) await discardPendingUnlinkKey(pendingUnlinkKey);
    }
  } catch {
    // 저장 실패면 다음에 다시
  }
}

async function isUnlinkSent(unlinkKey: PushUnlinkKey): Promise<boolean> {
  try {
    await unlinkPushDevice(unlinkKey);
    return true;
  } catch {
    return false;
  }
}

async function discardPendingUnlinkKey(sentUnlinkKey: PushUnlinkKey): Promise<void> {
  const pendingUnlinkKeys = await readPendingPushUnlinkKeys();
  await savePendingPushUnlinkKeys(pendingUnlinkKeys.filter((pending) => pending.unlinkKey !== sentUnlinkKey.unlinkKey));
}
