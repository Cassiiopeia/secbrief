/**
 * 로그인에 딸린 기기 저장 3개 (#239): 최근 로그인 공급자, 옮기기 답 대기, 옮기지 않은 기기 값 보관
 */
import { toSavedArticleEntries } from '../mappers/account-mapper';
import { ACCOUNT_PROVIDERS, type AccountProvider, type AccountSyncedState } from '../models/account';
import { DEFAULT_ALERT_DIGEST_SETTINGS, EMPTY_ALERT_INTERESTS, toAlertDigestSettings, toAlertInterests } from '../models/alert-interest';
import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

export async function readLastSignInProvider(): Promise<AccountProvider | undefined> {
  return readStoredJson(DEVICE_STORAGE_KEYS.lastSignInProvider, (value) => ACCOUNT_PROVIDERS.find((provider) => provider === value), undefined);
}

/** undefined 면 지움 (계정 삭제) */
export async function saveLastSignInProvider(provider: AccountProvider | undefined): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.lastSignInProvider, provider ?? null);
}

export async function readIsDeviceStateDecisionPending(): Promise<boolean> {
  return readStoredJson(DEVICE_STORAGE_KEYS.isDeviceStateDecisionPending, (value) => value === true, false);
}

export async function saveIsDeviceStateDecisionPending(isPending: boolean): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.isDeviceStateDecisionPending, isPending);
}

export async function readDeviceStateBackup(): Promise<AccountSyncedState | undefined> {
  return readStoredJson(DEVICE_STORAGE_KEYS.deviceStateBackup, toDeviceStateBackup, undefined);
}

/** undefined 면 지움 */
export async function saveDeviceStateBackup(deviceState: AccountSyncedState | undefined): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.deviceStateBackup, deviceState ?? null);
}

function toDeviceStateBackup(value: unknown): AccountSyncedState | undefined {
  if (typeof value !== 'object' || value === null) return undefined;
  const { interests, digest, savedArticles, readArticleIds } = value as Record<string, unknown>;
  // 저장 행의 글자 id > 매퍼가 읽는 숫자 id
  const savedArticleRows = Array.isArray(savedArticles) ? savedArticles.map((row) => ({ ...row, articleId: Number(row?.articleId) })) : [];
  return {
    interests: toAlertInterests(interests) ?? EMPTY_ALERT_INTERESTS,
    digest: toAlertDigestSettings(digest) ?? DEFAULT_ALERT_DIGEST_SETTINGS,
    savedArticles: toSavedArticleEntries(savedArticleRows),
    readArticleIds: Array.isArray(readArticleIds) ? readArticleIds.filter((id): id is string => typeof id === 'string') : [],
  };
}
