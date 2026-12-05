/**
 * 관심 있어요 서버 연동 (#240: 로그인 토큰 필수)
 */
import { toFollowedStories } from '../mappers/account-mapper';
import type { FollowedStory } from '../models/account';
import { deleteApiData, fetchApiData, putApiData } from './secbrief-api-client';

/** 따라가기(isFollowing true)·풀기: PUT·DELETE /api/v1/me/followed-articles/{id} (이미 그 상태여도 같은 응답, 100개면 FOLLOW_LIMIT_EXCEEDED) */
export async function saveArticleFollow(articleId: string, isFollowing: boolean): Promise<void> {
  const path = `/api/v1/me/followed-articles/${encodeURIComponent(articleId)}`;
  await (isFollowing ? putApiData<unknown>(path, {}) : deleteApiData<unknown>(path));
}

/** 관심 사안 목록: GET /api/v1/me/followed-stories (부르면 서버가 새 소식 기준 시각을 갱신) */
export async function fetchFollowedStories(): Promise<FollowedStory[]> {
  return toFollowedStories(await fetchApiData<unknown>('/api/v1/me/followed-stories'));
}

/** 관심 사안 새 소식 알림 켬·끔: PUT /api/v1/me/followed-story-alert */
export async function saveFollowedStoryAlert(isEnabled: boolean): Promise<void> {
  await putApiData<unknown>('/api/v1/me/followed-story-alert', { isEnabled });
}
