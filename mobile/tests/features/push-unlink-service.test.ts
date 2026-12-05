/**
 * 푸시 연결 해제 (#239): 로그아웃 때 대기로 > 성공하면 폐기, 실패는 남겨 다시
 * (서버·보안 저장소는 가짜)
 */
import { AppFailure, NETWORK_ERROR_CODE } from '@/core/error/app-failure';
import type { PushUnlinkKey } from '@/data/models/push-unlink-key';
import * as pushDeviceSource from '@/data/sources/push-device-source';
import { queueCurrentPushUnlink, rememberPushUnlinkKey, sendPendingPushUnlinks } from '@/features/notifications/push-unlink-service';

jest.mock('@/data/sources/push-device-source', () => ({ unlinkPushDevice: jest.fn() }));
const mockStored: { current?: PushUnlinkKey; pending: PushUnlinkKey[] } = { pending: [] };
jest.mock('@/data/sources/push-unlink-key-storage', () => ({
  readCurrentPushUnlinkKey: async () => mockStored.current,
  saveCurrentPushUnlinkKey: async (unlinkKey: PushUnlinkKey | undefined) => void (mockStored.current = unlinkKey),
  readPendingPushUnlinkKeys: async () => mockStored.pending,
  savePendingPushUnlinkKeys: async (unlinkKeys: PushUnlinkKey[]) => void (mockStored.pending = unlinkKeys),
}));

const server = jest.mocked(pushDeviceSource);
const LINK = { pushToken: 'ExponentPushToken[test]', unlinkKey: 'key-1' };

beforeEach(() => {
  jest.resetAllMocks();
  mockStored.current = undefined;
  mockStored.pending = [];
});

test('해제 키가 없는 응답은 저장하지 않고, 새 키는 지금 키를 바꿈', async () => {
  await rememberPushUnlinkKey(LINK.pushToken, 'key-1');
  await rememberPushUnlinkKey(LINK.pushToken, undefined);
  expect(mockStored.current).toEqual(LINK);
});

test('오프라인 로그아웃: 대기에 남고 다음에 보내면 폐기', async () => {
  mockStored.current = LINK;
  server.unlinkPushDevice.mockRejectedValueOnce(new AppFailure(NETWORK_ERROR_CODE, '인터넷 연결을 확인해 주세요.'));
  await queueCurrentPushUnlink();
  await sendPendingPushUnlinks();
  expect(mockStored).toEqual({ current: undefined, pending: [LINK] });
  await sendPendingPushUnlinks();
  expect(server.unlinkPushDevice).toHaveBeenLastCalledWith(LINK);
  expect(mockStored.pending).toEqual([]);
});

test('대기는 최근 5개까지, 같은 토큰은 새 키로', async () => {
  mockStored.pending = [1, 2, 3, 4, 5].map((order) => ({ pushToken: `token-${order}`, unlinkKey: `key-${order}` }));
  mockStored.current = { pushToken: 'token-5', unlinkKey: 'key-new' };
  await queueCurrentPushUnlink();
  mockStored.current = { pushToken: 'token-6', unlinkKey: 'key-6' };
  await queueCurrentPushUnlink();
  expect(mockStored.pending.map((pending) => pending.unlinkKey)).toEqual(['key-2', 'key-3', 'key-4', 'key-new', 'key-6']);
});
