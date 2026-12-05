/**
 * 좋아요 서버 연동 (#127 §6.2, #239: 로그인 토큰 필수)
 */
import { toArticleLikeState } from '../mappers/article-like-mapper';
import type { ArticleLikeState } from '../models/account';
import { deleteApiData, putApiData } from './secbrief-api-client';

/** 좋아요 누름(isLiked true)·풀기: PUT·DELETE /api/v1/articles/{id}/like (이미 그 상태여도 같은 응답) */
export async function saveArticleLike(articleId: string, isLiked: boolean): Promise<ArticleLikeState | undefined> {
  const path = `/api/v1/articles/${encodeURIComponent(articleId)}/like`;
  const response = isLiked ? await putApiData<unknown>(path, {}) : await deleteApiData<unknown>(path, {});
  return toArticleLikeState(response);
}
