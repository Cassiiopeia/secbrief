import { toSavedArticleEntries } from '../mappers/account-mapper';
import { MAXIMUM_SAVED_ARTICLE_COUNT, type SavedArticleEntry } from '../models/saved-article';
import { DEVICE_STORAGE_KEYS, readStoredJson, saveStoredJson } from './device-json-storage';

/** 기기에 저장한 소식 (#127, 최신 저장이 앞. 없음·깨진 값 > 빈 목록) */
export async function readStoredSavedArticles(): Promise<SavedArticleEntry[]> {
  return readStoredJson(DEVICE_STORAGE_KEYS.savedArticles, toStoredSavedArticles, []);
}

/** 저장한 소식 저장 (한도 넘는 오래된 것은 버림) */
export async function saveStoredSavedArticles(savedArticles: SavedArticleEntry[]): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.savedArticles, savedArticles.slice(0, MAXIMUM_SAVED_ARTICLE_COUNT));
}

/** 로그인 안내를 보였는지 (평생 1번) */
export async function readIsLoginPromptShown(): Promise<boolean> {
  return readStoredJson(DEVICE_STORAGE_KEYS.loginPromptShown, (parsedValue) => parsedValue === true, false);
}

export async function saveLoginPromptShown(): Promise<void> {
  await saveStoredJson(DEVICE_STORAGE_KEYS.loginPromptShown, true);
}

// 저장값은 글자 id 라 숫자 id 매퍼를 거치기 전 숫자로 바꿔 같은 검사를 씀
function toStoredSavedArticles(parsedValue: unknown): SavedArticleEntry[] {
  if (!Array.isArray(parsedValue)) return [];
  const rows = parsedValue.map((row: unknown) =>
    typeof row === 'object' && row !== null ? { ...row, articleId: Number((row as { articleId?: unknown }).articleId) } : row,
  );
  return toSavedArticleEntries(rows);
}
