/**
 * 저장한 소식 서버 연동 (#127 §6.2·6.3): 기사 묶음(비로그인 목록), 계정 저장 목록·넣기·빼기
 */
import { type SavedArticleWithItem, toArticlesByIds, toSavedArticlesWithItems } from '../mappers/account-mapper';
import type { BriefingItem } from '../models/briefing-item';
import { fetchApiData, putApiData, sendApiRequestWithoutResponse } from './secbrief-api-client';

// 기사 묶음 한 번에 받는 최대 개수 (서버 제한)
export const MAXIMUM_ARTICLES_BY_IDS_COUNT = 50;

/** 기사 묶음: GET /api/v1/articles/by-ids (50개씩 나눠 받아 요청 순서대로 잇기, 없는·숨긴 기사는 빠짐) */
export async function fetchArticlesByIds(articleIds: string[]): Promise<BriefingItem[]> {
  const idChunks: string[][] = [];
  for (let startIndex = 0; startIndex < articleIds.length; startIndex += MAXIMUM_ARTICLES_BY_IDS_COUNT) {
    idChunks.push(articleIds.slice(startIndex, startIndex + MAXIMUM_ARTICLES_BY_IDS_COUNT));
  }
  const chunkResults = await Promise.all(
    idChunks.map(async (idChunk) => toArticlesByIds(await fetchApiData<unknown>('/api/v1/articles/by-ids', { ids: idChunk.join(',') }))),
  );
  return chunkResults.flat();
}

/** 계정 저장 목록: GET /api/v1/me/saved-articles (최신 저장순, 지워진 기사는 빠짐) */
export async function fetchAccountSavedArticles(): Promise<SavedArticleWithItem[]> {
  return toSavedArticlesWithItems(await fetchApiData<unknown>('/api/v1/me/saved-articles'));
}

/** 계정에 저장: PUT /api/v1/me/saved-articles/{id} (이미 있으면 같은 응답, 300개면 SAVED_ARTICLE_LIMIT_EXCEEDED) */
export async function saveAccountSavedArticle(articleId: string): Promise<void> {
  await putApiData<unknown>(`/api/v1/me/saved-articles/${encodeURIComponent(articleId)}`, {});
}

/** 계정 저장 풀기: DELETE /api/v1/me/saved-articles/{id} (204) */
export async function deleteAccountSavedArticle(articleId: string): Promise<void> {
  await sendApiRequestWithoutResponse('DELETE', `/api/v1/me/saved-articles/${encodeURIComponent(articleId)}`);
}
