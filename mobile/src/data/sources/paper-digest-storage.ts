import { DEFAULT_PAPER_DIGEST_SETTINGS, type PaperDigestSettings, toPaperDigestSettings } from '../models/paper-digest-settings';
import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

/** 기기에 저장된 논문 묶음 알림 설정 (없음·읽기 실패·깨진 값 > 기본값: 꺼짐) */
export async function readStoredPaperDigestSettings(): Promise<PaperDigestSettings> {
  return readStoredJson(
    DEVICE_STORAGE_KEYS.paperDigest,
    (parsedValue) => toPaperDigestSettings(parsedValue) ?? DEFAULT_PAPER_DIGEST_SETTINGS,
    DEFAULT_PAPER_DIGEST_SETTINGS,
  );
}

/** 논문 묶음 알림 설정 저장 */
export async function saveStoredPaperDigestSettings(settings: PaperDigestSettings): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.paperDigest, settings);
}
