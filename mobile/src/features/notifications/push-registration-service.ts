import { recordLog } from '@/core/diagnostics/app-diagnostic-recorder';
import { readIsDeviceStateDecisionPending } from '@/data/sources/account-device-storage';
import {
  AppFailure,
  PUSH_PERMISSION_DENIED_ERROR_CODE,
  PUSH_TOKEN_ERROR_CODE,
  PUSH_UNAVAILABLE_ERROR_CODE,
  QUIET_HOURS_WITHOUT_ALERT_ERROR_CODE,
  toAppFailure,
} from '@/core/error/app-failure';
import type { SwitchableAlertCategory } from '@/data/models/alert-category';
import {
  type AlertDigestSettings,
  type AlertInterests,
  type InterestTag,
  hasAnyPushSubscription,
  toInterestsWithTag,
} from '@/data/models/alert-interest';
import type { QuietHours } from '@/data/models/quiet-hours';
import { readEnabledAlertCategories, saveEnabledAlertCategories } from '@/data/sources/alert-category-storage';
import {
  readStoredAlertDigestSettings,
  readStoredAlertInterests,
  saveStoredAlertDigestSettings,
  saveStoredAlertInterests,
} from '@/data/sources/alert-interest-storage';
import {
  ensureUrgentAlertChannel,
  fetchExpoPushToken,
  getPushPlatform,
  getPushUnavailableReason,
  isPushPermissionGranted,
  requestPushPermission,
} from '@/data/sources/device-notification-client';
import { getDeviceTimeZone } from '@/data/sources/device-time-zone';
import { readStoredPaperDigestSettings, saveStoredPaperDigestSettings } from '@/data/sources/paper-digest-storage';
import { savePaperDigestSettings } from '@/data/sources/paper-source';
import { savePushDevice, savePushDeviceInterest } from '@/data/sources/push-device-source';
import { readStoredQuietHours, saveStoredQuietHours } from '@/data/sources/quiet-hours-storage';

import { saveAccountAlertSettingsIfSignedIn } from '../account/account-interest-sync';
import { rememberPushUnlinkKey, sendPendingPushUnlinks } from './push-unlink-service';

/** 관심 기술·받는 방식 저장 결과: 서버까지 보냈는지 (알림을 못 쓰는 기기는 기기에만 저장) */
export interface AlertInterestSaveResult {
  interests: AlertInterests;
  digest: AlertDigestSettings;
  isSentToServer: boolean;
}

/**
 * 알림 종류 저장: 사용 가능 확인 > 채널 > 권한(켤 때만 요청) > 토큰 > 서버 PUT > 기기 저장
 * 실패는 AppFailure 로 던지고 기기 저장은 건드리지 않음 (서버와 기기 값이 어긋나지 않게)
 */
export async function saveAlertCategories(enabledAlertCategories: SwitchableAlertCategory[]): Promise<SwitchableAlertCategory[]> {
  ensurePushAvailable();
  await ensureUrgentAlertChannel();
  // 모두 끄는 요청은 권한 없이도 보냄 (관심 기술도 없으면 서버가 기기를 지움)
  if (enabledAlertCategories.length > 0) await ensurePushPermission();
  return (await registerPushDevice(enabledAlertCategories)).enabledAlertCategories;
}

/**
 * 방해 금지 시간 저장: 켠 알림(종류·관심 기술·논문 묶음)이 있을 때만 (서버 기기 행이 있어야 저장됨) > 서버 PUT > 기기 저장
 * 시간대는 지금 기기 시간대로 바꿔 보냄. 돌려주는 값은 서버가 저장한 값
 */
export async function saveQuietHours(quietHours: QuietHours): Promise<QuietHours> {
  ensurePushAvailable();
  const enabledAlertCategories = await readEnabledAlertCategories();
  if (!hasAnyPushSubscription(enabledAlertCategories, await readStoredAlertInterests(), await isPaperDigestOn())) {
    throw new AppFailure(QUIET_HOURS_WITHOUT_ALERT_ERROR_CODE, '알림 종류를 하나 이상 켠 뒤에 정해 주세요.');
  }
  await ensurePushPermission();
  return (await registerPushDevice(enabledAlertCategories, quietHours)).quietHours;
}

/**
 * 관심 기술·받는 방식 저장 (#93): (로그인 중이면 계정 > ) 기기 저장 (목록의 내 기술 칩은 알림과 상관없이 씀)
 * > 알림을 쓸 수 있는 기기면 권한 > 서버 PUT (고른 것이 있으면 권한을 요청), 쓸 수 없는 기기는 기기에만
 */
export async function saveAlertInterestSettings(interests: AlertInterests, digest: AlertDigestSettings): Promise<AlertInterestSaveResult> {
  // 로그인 중이면 계정 먼저 (#127, 기기 등록이 계정 값을 돌려주므로)
  await saveAccountAlertSettingsIfSignedIn(interests, digest);
  await saveStoredAlertInterests(interests);
  await saveStoredAlertDigestSettings(digest);
  if (getPushUnavailableReason() !== undefined) return { interests, digest, isSentToServer: false };
  const enabledAlertCategories = await readEnabledAlertCategories();
  // 받을 것도 알림 권한도 없는 기기는 기기에만. 권한이 있으면 빈 선택도 보냄 (전에 고른 관심 기술이 서버에 남아 알림이 계속 옴)
  const hasSubscription = hasAnyPushSubscription(enabledAlertCategories, interests, await isPaperDigestOn());
  if (!hasSubscription && !(await isPushPermissionGranted())) return { interests, digest, isSentToServer: false };
  await ensureUrgentAlertChannel();
  await ensurePushPermission();
  const saved = await registerPushDevice(enabledAlertCategories);
  return { interests: saved.interests, digest: saved.digest, isSentToServer: true };
}

/**
 * 관심 기술 1개 켜기·끄기 결과 (#128): 저장된 관심 기술 전체 + 어디까지 저장했는지
 * savedOnServer 서버까지, deviceOnly 알림을 못 쓰는 기기(웹)라 기기에만, permissionDenied 켰지만 권한이 없어 기기에만(허용하면 앱 시작 동기화로 서버에)
 */
export interface SingleAlertInterestSaveResult {
  interests: AlertInterests;
  outcome: 'savedOnServer' | 'deviceOnly' | 'permissionDenied';
}

/**
 * 관심 기술 1개 켜기·끄기 (#128): 알림 못 쓰는 기기·권한 없음 > 기기에만 (켤 때만 권한 요청) > 토큰 > 서버 PUT 1개 > 서버 값을 기기에 저장
 * 서버 실패는 AppFailure 로 던지고 기기 저장은 건드리지 않음 (화면이 미리 바꾼 값을 되돌림)
 */
export async function saveSingleAlertInterest(tag: InterestTag, isSubscribed: boolean): Promise<SingleAlertInterestSaveResult> {
  const deviceInterests = toInterestsWithTag(await readStoredAlertInterests(), tag, isSubscribed);
  await saveAccountAlertSettingsIfSignedIn(deviceInterests);
  if (getPushUnavailableReason() !== undefined) {
    await saveStoredAlertInterests(deviceInterests);
    return { interests: deviceInterests, outcome: 'deviceOnly' };
  }
  await ensureUrgentAlertChannel();
  const isPermissionGranted = (await isPushPermissionGranted()) || (isSubscribed && (await requestPushPermission()));
  if (!isPermissionGranted) {
    // 권한 없는 기기는 서버에 보낼 토큰이 없음: 관심 기술에만 넣어 두고 내 기술 칩에 씀
    await saveStoredAlertInterests(deviceInterests);
    return { interests: deviceInterests, outcome: isSubscribed ? 'permissionDenied' : 'deviceOnly' };
  }
  const pushToken = await fetchExpoPushToken().catch(() => {
    throw new AppFailure(PUSH_TOKEN_ERROR_CODE, '알림을 준비하지 못했어요. 잠시 후 다시 시도해 주세요.');
  });
  const savedSettings = await savePushDeviceInterest({ pushToken, platform: getPushPlatform(), ...tag, isSubscribed });
  const savedInterests = savedSettings.interests ?? deviceInterests;
  await saveEnabledAlertCategories(savedSettings.enabledAlertCategories);
  await saveStoredAlertInterests(savedInterests);
  if (savedSettings.quietHours !== undefined) await saveStoredQuietHours(savedSettings.quietHours);
  if (savedSettings.digest !== undefined) await saveStoredAlertDigestSettings(savedSettings.digest);
  return { interests: savedInterests, outcome: 'savedOnServer' };
}

/**
 * 앱 시작 동기화: 기기에 켠 종류·관심 기술·논문 묶음이 있을 때만 토큰을 다시 받아 서버에 등록 (토큰 교체 대응)
 * 로그인의 옮기기 답을 기다리는 중이면 건너뜀 (서버가 돌려주는 계정 값이 기기 값을 덮지 않게, #239)
 * OS 권한이 꺼졌으면 기기 값을 모두 끔으로 맞추고 서버 기기도 지움. 돌려주는 값은 동기화 뒤의 켠 종류
 */
export async function syncPushRegistrationOnLaunch(): Promise<SwitchableAlertCategory[]> {
  await sendPendingPushUnlinks(); // (등록할 값이 없는 기기도 못 보낸 로그아웃 해제는 보냄)
  const storedAlertCategories = await readEnabledAlertCategories();
  if (await readIsDeviceStateDecisionPending()) return storedAlertCategories;
  const hasSubscription = hasAnyPushSubscription(storedAlertCategories, await readStoredAlertInterests(), await isPaperDigestOn());
  if (!hasSubscription || getPushUnavailableReason() !== undefined) return storedAlertCategories;
  if (!(await isPushPermissionGranted())) {
    await saveEnabledAlertCategories([]);
    // 서버 기기 삭제는 되는 만큼만 (관심 기술이 남아 있으면 서버가 기기를 지우지 않음, 권한 없는 토큰은 서버가 무효 토큰으로 정리)
    await registerPushDevice([]).catch(() => undefined);
    return [];
  }
  await ensureUrgentAlertChannel();
  return (await registerPushDevice(storedAlertCategories)).enabledAlertCategories;
}

/** 계정 구독 알림(CVE 변경·따라간 사안)을 이 기기가 받을 수 있는지: 받음, 권한 꺼짐, 알림 없는 환경 */
export type AccountAlertPushState = 'ready' | 'permissionDenied' | 'unavailable';

/**
 * 계정 구독 알림용 기기 등록 (#426): 사용 가능 확인 > 채널 > 권한(요청은 켜는 동작에서만) > 서버 PUT
 * 켠 알림 종류가 없어도 보냄 (계정 구독이 있으면 서버가 기기를 남기고, 없으면 만들지 않음)
 */
export async function registerDeviceForAccountAlerts({ shouldAskPermission }: { shouldAskPermission: boolean }): Promise<AccountAlertPushState> {
  if (getPushUnavailableReason() !== undefined) return 'unavailable';
  await ensureUrgentAlertChannel();
  const isPermissionGranted = (await isPushPermissionGranted()) || (shouldAskPermission && (await requestPushPermission()));
  if (!isPermissionGranted) return 'permissionDenied';
  await registerPushDevice(await readEnabledAlertCategories());
  return 'ready';
}

/** 지금 기기 푸시 토큰 (권한을 묻지 않음, #165 알림 피드백): 알림을 못 쓰는 기기·권한 없음·토큰 실패는 없음 */
export async function findPushTokenWithoutAsking(): Promise<string | undefined> {
  if (getPushUnavailableReason() !== undefined || !(await isPushPermissionGranted())) return undefined;
  return fetchExpoPushToken().catch(() => undefined);
}

async function isPaperDigestOn(): Promise<boolean> {
  return (await readStoredPaperDigestSettings()).cadence !== 'OFF';
}

// 켠 논문 묶음을 이 토큰에 다시 저장 (실패해도 기기 등록은 진행: 다음 앱 시작에 다시 시도)
async function restorePaperDigest(pushToken: string): Promise<void> {
  const settings = await readStoredPaperDigestSettings();
  if (settings.cadence === 'OFF') return;
  try {
    const saved = await savePaperDigestSettings({ ...settings, pushToken, platform: getPushPlatform(), timeZone: getDeviceTimeZone() });
    await saveStoredPaperDigestSettings(saved.settings);
  } catch (error) {
    recordLog('warn', `[push registration] paper digest restore failed : ${toAppFailure(error).errorCode}`);
  }
}

function ensurePushAvailable(): void {
  if (getPushUnavailableReason() !== undefined) {
    throw new AppFailure(PUSH_UNAVAILABLE_ERROR_CODE, '이 기기에서는 알림을 받을 수 없어요.');
  }
}

/** 권한 확인 > 없으면 요청 > 그래도 없으면 거부 실패 (논문 묶음 저장도 씀) */
export async function ensurePushPermission(): Promise<void> {
  if (await isPushPermissionGranted()) return;
  if (await requestPushPermission()) return;
  throw new AppFailure(PUSH_PERMISSION_DENIED_ERROR_CODE, '기기 설정에서 알림을 허용해 주세요.');
}

/**
 * 토큰 발급 > 서버 PUT(방해 금지 시간·관심 기술·받는 방식은 늘 함께, 시간대는 지금 기기 값) > 서버가 돌려준 값을 기기에 저장
 * 서버가 어떤 칸을 돌려주지 않으면(이전 서버) 보낸 값을 그대로 저장
 */
async function registerPushDevice(
  enabledAlertCategories: SwitchableAlertCategory[],
  requestedQuietHours?: QuietHours,
): Promise<{ enabledAlertCategories: SwitchableAlertCategory[]; quietHours: QuietHours; interests: AlertInterests; digest: AlertDigestSettings }> {
  await sendPendingPushUnlinks(); // (연결이 남은 기기는 로그아웃 상태의 등록이 반영되지 않음)
  const pushToken = await fetchExpoPushToken().catch(() => {
    throw new AppFailure(PUSH_TOKEN_ERROR_CODE, '알림을 준비하지 못했어요. 잠시 후 다시 시도해 주세요.');
  });
  // 논문 묶음 먼저 (토큰이 바뀌었으면 서버는 논문 구독이 있어야 새 기기 행을 남김)
  await restorePaperDigest(pushToken);
  const quietHours = { ...(requestedQuietHours ?? (await readStoredQuietHours())), timeZone: getDeviceTimeZone() };
  const interests = await readStoredAlertInterests();
  const digest = await readStoredAlertDigestSettings();
  const savedSettings = await savePushDevice({ pushToken, platform: getPushPlatform(), enabledAlertCategories, quietHours, interests, digest });
  await rememberPushUnlinkKey(pushToken, savedSettings.unlinkKey);
  const saved = {
    enabledAlertCategories: savedSettings.enabledAlertCategories,
    quietHours: savedSettings.quietHours ?? quietHours,
    interests: savedSettings.interests ?? interests,
    digest: savedSettings.digest ?? digest,
  };
  await saveEnabledAlertCategories(saved.enabledAlertCategories);
  await saveStoredQuietHours(saved.quietHours);
  await saveStoredAlertInterests(saved.interests);
  await saveStoredAlertDigestSettings(saved.digest);
  return saved;
}
