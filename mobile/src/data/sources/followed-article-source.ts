/**
 * 관심 있어요 서버 연동 (#240: 로그인 토큰 필수)
 */
import { deleteApiData, putApiData } from './secbrief-api-client';

/** 따라가기(isFollowing true)·풀기: PUT·DELETE /api/v1/me/followed-articles/{id} (이미 그 상태여도 같은 응답, 100개면 FOLLOW_LIMIT_EXCEEDED) */
export async function saveArticleFollow(articleId: string, isFollowing: boolean): Promise<void> {
  const path = `/api/v1/me/followed-articles/${encodeURIComponent(articleId)}`;
  await (isFollowing ? putApiData<unknown>(path, {}) : deleteApiData<unknown>(path));
}
