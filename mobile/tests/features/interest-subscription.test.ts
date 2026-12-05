/**
 * 관심 기술 1개 켜기·끄기 (#128): 묶음 계산, 저장 흐름 4경우(서버까지·웹 기기에만·권한 거부·서버 실패), 알림 막대 문구
 * (기기 알림·서버·저장소는 가짜)
 */
import { AppFailure, NETWORK_ERROR_CODE } from '@/core/error/app-failure';
import { EMPTY_ALERT_INTERESTS, hasAlertInterest, toInterestsWithTag } from '@/data/models/alert-interest';
import * as alertCategoryStorage from '@/data/sources/alert-category-storage';
import * as alertInterestStorage from '@/data/sources/alert-interest-storage';
import * as deviceNotificationClient from '@/data/sources/device-notification-client';
import * as pushDeviceSource from '@/data/sources/push-device-source';
import { saveSingleAlertInterest } from '@/features/notifications/push-registration-service';
import { toSubscriptionFailedMessage, toSubscriptionSavedMessage } from '@/features/interests/interest-subscription-texts';

jest.mock('@/data/sources/account-device-storage', () => ({ readIsDeviceStateDecisionPending: jest.fn(async () => false) }));
jest.mock('@/data/sources/alert-category-storage', () => ({ readEnabledAlertCategories: jest.fn(), saveEnabledAlertCategories: jest.fn() }));
jest.mock('@/data/sources/device-notification-client', () => ({
  ensureUrgentAlertChannel: jest.fn(),
  fetchExpoPushToken: jest.fn(),
  getPushPlatform: jest.fn(),
  getPushUnavailableReason: jest.fn(),
  isPushPermissionGranted: jest.fn(),
  requestPushPermission: jest.fn(),
}));
jest.mock('@/data/sources/push-device-source', () => ({ savePushDevice: jest.fn(), savePushDeviceInterest: jest.fn() }));
jest.mock('@/features/notifications/push-unlink-service', () => ({ rememberPushUnlinkKey: jest.fn(), sendPendingPushUnlinks: jest.fn() }));
jest.mock('@/data/sources/quiet-hours-storage', () => ({ readStoredQuietHours: jest.fn(), saveStoredQuietHours: jest.fn() }));
jest.mock('@/data/sources/device-time-zone', () => ({ getDeviceTimeZone: () => 'Asia/Seoul' }));
jest.mock('@/data/sources/alert-interest-storage', () => ({
  readStoredAlertInterests: jest.fn(),
  saveStoredAlertInterests: jest.fn(),
  readStoredAlertDigestSettings: jest.fn(),
  saveStoredAlertDigestSettings: jest.fn(),
}));

const device = jest.mocked(deviceNotificationClient);
const server = jest.mocked(pushDeviceSource);
const interestStore = jest.mocked(alertInterestStorage);
const categoryStore = jest.mocked(alertCategoryStorage);

const FIELD_TAG = { kind: 'FIELD', code: 'sample-field' } as const;
const STORED_INTERESTS = { productCodes: ['sample-product'], fieldCodes: [], ecosystemCodes: [] };

beforeEach(() => {
  jest.resetAllMocks();
  device.getPushUnavailableReason.mockReturnValue(undefined);
  device.getPushPlatform.mockReturnValue('IOS');
  device.isPushPermissionGranted.mockResolvedValue(true);
  device.fetchExpoPushToken.mockResolvedValue('ExponentPushToken[test]');
  interestStore.readStoredAlertInterests.mockResolvedValue(STORED_INTERESTS);
});

describe('관심 기술 묶음 계산', () => {
  test('켜면 그 종류 끝에 넣고 다른 종류는 그대로, 두 번 켜도 하나', () => {
    const once = toInterestsWithTag(STORED_INTERESTS, FIELD_TAG, true);
    expect(once).toEqual({ productCodes: ['sample-product'], fieldCodes: ['sample-field'], ecosystemCodes: [] });
    expect(toInterestsWithTag(once, FIELD_TAG, true)).toEqual(once);
    expect(hasAlertInterest(once, FIELD_TAG)).toBe(true);
  });

  test('끄면 그 code 만 빠짐', () => {
    const turnedOff = toInterestsWithTag({ ...STORED_INTERESTS, fieldCodes: ['sample-field'] }, FIELD_TAG, false);
    expect(turnedOff).toEqual(STORED_INTERESTS);
    expect(hasAlertInterest(turnedOff, FIELD_TAG)).toBe(false);
  });
});

describe('saveSingleAlertInterest', () => {
  test('권한이 있으면 1개만 서버에 보내고 서버가 돌려준 값을 기기에 저장', async () => {
    const serverInterests = { ...STORED_INTERESTS, fieldCodes: ['sample-field'] };
    server.savePushDeviceInterest.mockResolvedValue({ enabledAlertCategories: ['KEV'], interests: serverInterests });

    const saveResult = await saveSingleAlertInterest(FIELD_TAG, true);

    expect(server.savePushDeviceInterest).toHaveBeenCalledWith({
      pushToken: 'ExponentPushToken[test]',
      platform: 'IOS',
      kind: 'FIELD',
      code: 'sample-field',
      isSubscribed: true,
    });
    expect(saveResult).toEqual({ interests: serverInterests, outcome: 'savedOnServer' });
    expect(interestStore.saveStoredAlertInterests).toHaveBeenCalledWith(serverInterests);
    expect(categoryStore.saveEnabledAlertCategories).toHaveBeenCalledWith(['KEV']);
  });

  test('알림을 못 쓰는 기기(웹)는 기기에만 저장', async () => {
    device.getPushUnavailableReason.mockReturnValue('WEB');

    const saveResult = await saveSingleAlertInterest(FIELD_TAG, true);

    expect(saveResult.outcome).toBe('deviceOnly');
    expect(server.savePushDeviceInterest).not.toHaveBeenCalled();
    expect(interestStore.saveStoredAlertInterests).toHaveBeenCalledWith({ ...STORED_INTERESTS, fieldCodes: ['sample-field'] });
  });

  test('켤 때 권한을 묻고 거부하면 관심 기술에만 넣음 (서버 안 부름)', async () => {
    device.isPushPermissionGranted.mockResolvedValue(false);
    device.requestPushPermission.mockResolvedValue(false);

    const saveResult = await saveSingleAlertInterest(FIELD_TAG, true);

    expect(device.requestPushPermission).toHaveBeenCalled();
    expect(saveResult.outcome).toBe('permissionDenied');
    expect(server.savePushDeviceInterest).not.toHaveBeenCalled();
  });

  test('끌 때는 권한을 묻지 않음', async () => {
    device.isPushPermissionGranted.mockResolvedValue(false);

    const saveResult = await saveSingleAlertInterest({ kind: 'PRODUCT', code: 'sample-product' }, false);

    expect(device.requestPushPermission).not.toHaveBeenCalled();
    expect(saveResult).toEqual({ interests: EMPTY_ALERT_INTERESTS, outcome: 'deviceOnly' });
  });

  test('서버 실패는 그대로 던지고 기기 저장은 건드리지 않음 (화면이 되돌림)', async () => {
    server.savePushDeviceInterest.mockRejectedValue(new AppFailure(NETWORK_ERROR_CODE, '연결을 확인해 주세요.'));

    await expect(saveSingleAlertInterest(FIELD_TAG, true)).rejects.toMatchObject({ errorCode: NETWORK_ERROR_CODE });
    expect(interestStore.saveStoredAlertInterests).not.toHaveBeenCalled();
  });
});

describe('알림 막대 문구', () => {
  test('서버까지: 켰어요·껐어요', () => {
    expect(toSubscriptionSavedMessage('네트워크 장비', true, 'savedOnServer')).toBe('네트워크 장비 알림을 켰어요');
    expect(toSubscriptionSavedMessage('네트워크 장비', false, 'savedOnServer')).toBe('네트워크 장비 알림을 껐어요');
  });

  test('권한 없음: 받침에 맞는 조사, 한글로 끝나지 않으면 조사 없이', () => {
    expect(toSubscriptionSavedMessage('네트워크 장비', true, 'permissionDenied')).toBe('관심 기술에 네트워크 장비를 넣었어요');
    expect(toSubscriptionSavedMessage('웹 서버', true, 'permissionDenied')).toBe('관심 기술에 웹 서버를 넣었어요');
    expect(toSubscriptionSavedMessage('운영체제', true, 'permissionDenied')).toBe('관심 기술에 운영체제를 넣었어요');
    expect(toSubscriptionSavedMessage('클라우드 플랫폼', true, 'permissionDenied')).toBe('관심 기술에 클라우드 플랫폼을 넣었어요');
    expect(toSubscriptionSavedMessage('Example', true, 'permissionDenied')).toBe('관심 기술에 넣었어요: Example');
  });

  test('실패: 에러 코드 함께', () => {
    expect(toSubscriptionFailedMessage(true, NETWORK_ERROR_CODE)).toBe(`알림을 켜지 못했어요. 다시 눌러 주세요 (${NETWORK_ERROR_CODE})`);
  });
});
