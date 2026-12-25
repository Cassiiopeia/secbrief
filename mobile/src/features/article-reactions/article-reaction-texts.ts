/** 좋아요·관심 있어요 문구 단일 원본 (#240, 해요체) */
export const ARTICLE_REACTION_TEXTS = {
  likeAccessibilityLabel: '좋아요',
  unlikeAccessibilityLabel: '좋아요 풀기',
  followLabel: '관심 있어요',
  followAccessibilityLabel: '이 사안 따라가기',
  followCaption: '이 사안에 새 소식이 오면 프로필에 표시하고 알려 드려요',
  // 알림 권한이 꺼진 기기 (#426)
  blockedFollowCaption: '이 사안에 새 소식이 오면 프로필에 표시해요',
  followedMessage: '이 사안을 따라가요',
  unfollowedMessage: '따라가기를 풀었어요',
  followLimitReachedMessage: '관심 사안은 100개까지 둘 수 있어요.',
} as const;

/** 좋아요 버튼 읽기 도우미 문구: 숫자가 보이면 함께 */
export function toLikeAccessibilityLabel(isLiked: boolean, likeCount: number): string {
  const action = isLiked ? ARTICLE_REACTION_TEXTS.unlikeAccessibilityLabel : ARTICLE_REACTION_TEXTS.likeAccessibilityLabel;
  return likeCount > 0 ? `${action}, ${likeCount}명` : action;
}
