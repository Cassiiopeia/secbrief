/**
 * 좋아요 서버 연동 (#127 §6.2): 누름·풀기, 누른 기사 조회. 주인은 로그인 토큰(있으면) 또는 설치 id
 */
import { toArticleLikeState, toLikedArticleIds } from '../mappers/article-like-mapper';
import type { ArticleLikeState } from '../models/account';
import { readOrCreateInstallationId } from './feedback-outbox-storage';
import { deleteApiData, postApiData, putApiData } from './secbrief-api-client';

/** 좋아요 누름(isLiked true)·풀기: PUT·DELETE /api/v1/articles/{id}/like (이미 그 상태여도 같은 응답) */
export async function saveArticleLike(articleId: string, isLiked: boolean): Promise<ArticleLikeState | undefined> {
  const path = `/api/v1/articles/${encodeURIComponent(articleId)}/like`;
  const requestBody = { installationId: await readOrCreateInstallationId() };
  const response = isLiked ? await putApiData<unknown>(path, requestBody) : await deleteApiData<unknown>(path, requestBody);
  return toArticleLikeState(response);
}

/** 내가 누른 기사: POST /api/v1/articles/likes/state (50개까지) */
export async function fetchLikedArticleIds(articleIds: string[]): Promise<string[]> {
  const requestBody = { installationId: await readOrCreateInstallationId(), articleIds: articleIds.map(Number) };
  return toLikedArticleIds(await postApiData<unknown>('/api/v1/articles/likes/state', requestBody));
}
