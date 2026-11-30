/**
 * 새 논문 묶음 알림 (#193): 분야 알약 켜기·끄기 규칙, 문구, 저장 흐름(웹은 기기에만, 켤 때 권한·서버, 실패 시 기기 저장 안 함), 푸시 누름 경로
 * (기기 알림·서버·저장소는 가짜)
 */
import { AppFailure, PUSH_PERMISSION_DENIED_ERROR_CODE } from '@/core/error/app-failure';
import { DEFAULT_PAPER_DIGEST_SETTINGS, type PaperDigestSettings, toPaperDigestSettings } from '@/data/models/paper-digest-settings';
import * as deviceNotificationClient from '@/data/sources/device-notification-client';
import * as paperDigestStorage from '@/data/sources/paper-digest-storage';
import * as paperSource from '@/data/sources/paper-source';
import { isTabRoute, toNotificationTarget } from '@/features/notifications/notification-target-route';
import { savePaperDigest } from '@/features/papers/paper-digest-service';
import {
  isAllPaperTopicsSubscribed,
  isPaperTopicSubscribed,
  toPaperDigestSavedMessage,
  toPaperDigestSwitchDetail,
  toPaperDigestTopicSummary,
  toPaperDigestWithToggledTopic,
  toPaperDigestWithTopic,
} from '@/features/papers/paper-digest-view-state';

// 묶음 저장이 부르는 알림 등록 모듈이 다른 기기 저장소도 불러옴
jest.mock('@react-native-async-storage/async-storage', () =>
  jest.requireActual('@react-native-async-storage/async-storage/jest/async-storage-mock'),
);
jest.mock('@/data/sources/device-notification-client', () => ({
  ensureUrgentAlertChannel: jest.fn(),
  fetchExpoPushToken: jest.fn(),
  getPushPlatform: jest.fn(() => 'ANDROID'),
  getPushUnavailableReason: jest.fn(),
  isPushPermissionGranted: jest.fn(),
  requestPushPermission: jest.fn(),
}));
jest.mock('@/data/sources/paper-digest-storage', () => ({ saveStoredPaperDigestSettings: jest.fn(), readStoredPaperDigestSettings: jest.fn() }));
jest.mock('@/data/sources/paper-source', () => ({ savePaperDigestSettings: jest.fn() }));
jest.mock('@/data/sources/device-time-zone', () => ({ getDeviceTimeZone: () => 'Asia/Seoul' }));

const deviceNotification = jest.mocked(deviceNotificationClient);
const storage = jest.mocked(paperDigestStorage);
const source = jest.mocked(paperSource);

const VISIBLE_TOPIC_CODES = ['AI_SECURITY', 'CRYPTOGRAPHY', 'NETWORK'];
const TOPIC_NAME_BY_CODE = new Map([
  ['AI_SECURITY', 'AI·LLM 보안'],
  ['CRYPTOGRAPHY', '암호'],
  ['NETWORK', '네트워크'],
]);
const weekly = (topicCodes: string[]): PaperDigestSettings => ({ ...DEFAULT_PAPER_DIGEST_SETTINGS, cadence: 'WEEKLY', topicCodes });

describe('분야 알약', () => {
  test('꺼진 상태에서 켜면 그 분야만, 켜진 상태에서 켜면 목록에 더함(글자순)', () => {
    expect(toPaperDigestWithTopic(DEFAULT_PAPER_DIGEST_SETTINGS, 'CRYPTOGRAPHY', true, VISIBLE_TOPIC_CODES)).toEqual(weekly(['CRYPTOGRAPHY']));
    expect(toPaperDigestWithTopic(weekly(['NETWORK']), 'AI_SECURITY', true, VISIBLE_TOPIC_CODES)).toEqual(weekly(['AI_SECURITY', 'NETWORK']));
  });

  test('모든 분야(빈 목록)에서 하나를 끄면 나머지 보이는 분야, 마지막 분야를 끄면 묶음 끔', () => {
    expect(toPaperDigestWithTopic(weekly([]), 'NETWORK', false, VISIBLE_TOPIC_CODES)).toEqual(weekly(['AI_SECURITY', 'CRYPTOGRAPHY']));
    expect(toPaperDigestWithTopic(weekly(['NETWORK']), 'NETWORK', false, VISIBLE_TOPIC_CODES)).toEqual(DEFAULT_PAPER_DIGEST_SETTINGS);
  });

  test('받는지: 꺼짐은 모두 아님, 빈 목록은 모든 분야', () => {
    expect(isPaperTopicSubscribed(DEFAULT_PAPER_DIGEST_SETTINGS, 'NETWORK')).toBe(false);
    expect(isPaperTopicSubscribed(weekly([]), 'NETWORK')).toBe(true);
    expect(isPaperTopicSubscribed(weekly(['AI_SECURITY']), 'NETWORK')).toBe(false);
    expect(isAllPaperTopicsSubscribed(weekly([]))).toBe(true);
    expect(isAllPaperTopicsSubscribed(weekly(['AI_SECURITY']))).toBe(false);
  });

  test('더보기 분야 칩: 켜짐 유지, 모두 빼면 빈 목록(모든 분야)', () => {
    expect(toPaperDigestWithToggledTopic(weekly(['NETWORK']), 'AI_SECURITY')).toEqual(weekly(['AI_SECURITY', 'NETWORK']));
    expect(toPaperDigestWithToggledTopic(weekly(['NETWORK']), 'NETWORK')).toEqual(weekly([]));
  });
});

describe('문구', () => {
  test('스위치 아래 줄과 분야 요약 (보이지 않는 code 는 셈하지 않음)', () => {
    expect(toPaperDigestSwitchDetail(DEFAULT_PAPER_DIGEST_SETTINGS, TOPIC_NAME_BY_CODE)).toBe('받지 않아요');
    expect(toPaperDigestSwitchDetail(weekly([]), TOPIC_NAME_BY_CODE)).toBe('매주 월요일 오전 9:00 · 모든 분야');
    expect(toPaperDigestTopicSummary(weekly(['AI_SECURITY', 'GONE', 'NETWORK']), TOPIC_NAME_BY_CODE)).toBe('AI·LLM 보안 외 1개');
  });

  test('저장 알림 막대: 켬·바꿈·끔, 알림을 못 쓰는 기기는 앱 안내를 붙임', () => {
    const saved = { settings: weekly(['CRYPTOGRAPHY']), outcome: 'saved' as const };
    expect(toPaperDigestSavedMessage(DEFAULT_PAPER_DIGEST_SETTINGS, saved)).toBe('새 논문 묶음을 켰어요');
    expect(toPaperDigestSavedMessage(weekly([]), saved)).toBe('새 논문 묶음을 바꿨어요');
    expect(toPaperDigestSavedMessage(weekly([]), { settings: DEFAULT_PAPER_DIGEST_SETTINGS, outcome: 'deviceOnly' })).toBe(
      '새 논문 묶음을 껐어요. 알림은 앱에서 받을 수 있어요',
    );
  });

  test('저장값 읽기: 모르는 주기·요일·시각은 기본값 (꺼짐, 월요일 09:00)', () => {
    expect(toPaperDigestSettings({ cadence: 'DAILY', topicCodes: ['A', 3], dayOfWeek: 'FUNDAY', deliveryTime: '25:00' })).toEqual({
      ...DEFAULT_PAPER_DIGEST_SETTINGS,
      topicCodes: ['A'],
    });
  });
});

describe('저장 흐름', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    deviceNotification.getPushUnavailableReason.mockReturnValue(undefined);
    deviceNotification.isPushPermissionGranted.mockResolvedValue(true);
    deviceNotification.fetchExpoPushToken.mockResolvedValue('ExponentPushToken[test]');
  });

  test('알림을 못 쓰는 기기(웹)는 서버 없이 기기에만', async () => {
    deviceNotification.getPushUnavailableReason.mockReturnValue('WEB');
    await expect(savePaperDigest(weekly([]))).resolves.toEqual({ settings: weekly([]), outcome: 'deviceOnly' });
    expect(source.savePaperDigestSettings).not.toHaveBeenCalled();
    expect(storage.saveStoredPaperDigestSettings).toHaveBeenCalledWith(weekly([]));
  });

  test('켜기: 토큰·플랫폼·시간대를 붙여 서버 PUT > 서버 값을 기기에 저장', async () => {
    source.savePaperDigestSettings.mockResolvedValue({ settings: weekly(['CRYPTOGRAPHY']), isDeviceRegistered: true });
    const saveResult = await savePaperDigest(weekly(['CRYPTOGRAPHY', 'GONE']));
    expect(source.savePaperDigestSettings).toHaveBeenCalledWith({
      ...weekly(['CRYPTOGRAPHY', 'GONE']),
      pushToken: 'ExponentPushToken[test]',
      platform: 'ANDROID',
      timeZone: 'Asia/Seoul',
    });
    expect(saveResult).toEqual({ settings: weekly(['CRYPTOGRAPHY']), outcome: 'saved' });
    expect(storage.saveStoredPaperDigestSettings).toHaveBeenCalledWith(weekly(['CRYPTOGRAPHY']));
  });

  test('켜기에 권한을 거부하면 실패 (서버·기기 저장 없음)', async () => {
    deviceNotification.isPushPermissionGranted.mockResolvedValue(false);
    deviceNotification.requestPushPermission.mockResolvedValue(false);
    await expect(savePaperDigest(weekly([]))).rejects.toMatchObject({ errorCode: PUSH_PERMISSION_DENIED_ERROR_CODE });
    expect(source.savePaperDigestSettings).not.toHaveBeenCalled();
    expect(storage.saveStoredPaperDigestSettings).not.toHaveBeenCalled();
  });

  test('권한 없는 기기의 끄기는 기기에만, 서버 실패는 기기 저장 안 함', async () => {
    deviceNotification.isPushPermissionGranted.mockResolvedValue(false);
    await expect(savePaperDigest(DEFAULT_PAPER_DIGEST_SETTINGS)).resolves.toMatchObject({ outcome: 'deviceOnly' });

    deviceNotification.isPushPermissionGranted.mockResolvedValue(true);
    storage.saveStoredPaperDigestSettings.mockClear();
    source.savePaperDigestSettings.mockRejectedValue(new AppFailure('VALIDATION_ERROR', '요청 값을 확인해 주세요.'));
    await expect(savePaperDigest(weekly([]))).rejects.toMatchObject({ errorCode: 'VALIDATION_ERROR' });
    expect(storage.saveStoredPaperDigestSettings).not.toHaveBeenCalled();
  });
});

describe('푸시 누름', () => {
  test('PAPER_DIGEST 는 묶음 화면, targetTab=papers 는 논문 탭(탭으로 바꿈)', () => {
    expect(toNotificationTarget({ notificationId: '31', notificationKind: 'PAPER_DIGEST', targetTab: 'papers' })).toEqual({
      route: '/papers/digest/31',
      notificationId: 31,
    });
    const tabTarget = toNotificationTarget({ targetTab: 'papers' });
    expect(tabTarget.route).toBe('/papers');
    expect(isTabRoute(tabTarget.route)).toBe(true);
  });
});
