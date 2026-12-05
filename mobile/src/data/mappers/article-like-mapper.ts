/**
 * 좋아요 응답 매퍼 (#127 §6.2): 누름·풀기 결과, 누른 기사 목록
 */
import type { ArticleLikeState } from '../models/account';
import { isObject } from './unknown-value-guards';

/** 좋아요 응답 > 상태 (모양이 틀리면 undefined: 화면은 낙관적으로 바꾼 값을 유지) */
export function toArticleLikeState(response: unknown): ArticleLikeState | undefined {
  if (!isObject(response)) return undefined;
  const { articleId, isLiked, likeCount } = response;
  if (typeof articleId !== 'number' || typeof isLiked !== 'boolean' || !isLikeCount(likeCount)) return undefined;
  return { articleId: String(articleId), isLiked, likeCount };
}

/** 누른 기사 목록 응답 > 글자 id 묶음 */
export function toLikedArticleIds(response: unknown): string[] {
  if (!isObject(response) || !Array.isArray(response.likedArticleIds)) return [];
  return response.likedArticleIds.filter((articleId): articleId is number => typeof articleId === 'number').map(String);
}

/** 상세 응답 likeCount > 0 이상 정수 (이 필드가 생기기 전 서버는 없음 > undefined: 숫자 없이 엄지만) */
export function toArticleLikeCount(value: unknown): number | undefined {
  return isLikeCount(value) ? value : undefined;
}

function isLikeCount(value: unknown): value is number {
  return typeof value === 'number' && Number.isInteger(value) && value >= 0;
}
