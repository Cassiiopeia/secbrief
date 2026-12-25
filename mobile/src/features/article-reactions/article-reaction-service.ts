/**
 * 좋아요·관심 있어요 (#240): 상세 캐시를 먼저 바꾸고(낙관적) > 서버 요청 > 실패하면 되돌리고 알림 (에러 코드 포함)
 */
import type { QueryClient } from '@tanstack/react-query';

import { toAppFailure } from '@/core/error/app-failure';
import type { ArticleDetail, ArticleViewer } from '@/data/models/article-detail';
import { saveArticleLike } from '@/data/sources/article-like-source';
import { saveArticleFollow } from '@/data/sources/followed-article-source';
import { showSbToast } from '@/design';

import { toFailureToastMessage } from '../account/account-texts';
import { toArticleDetailQueryKey } from '../article-detail/article-detail-query-key';
import { enableAccountAlertPush } from '../notifications/account-alert-push';
import { ARTICLE_REACTION_TEXTS } from './article-reaction-texts';

const NOTHING_PRESSED: ArticleViewer = { isSaved: false, isLiked: false, isFollowing: false };

/** 좋아요 누름·풀기: 숫자도 같이 바꾸고, 성공하면 서버 숫자로 맞춤 */
export async function setArticleLike(queryClient: QueryClient, articleId: string, isLiked: boolean): Promise<void> {
  await applyWithRollback(
    queryClient,
    articleId,
    (detail) => toDetailWithLike(detail, isLiked),
    async () => {
      const likeState = await saveArticleLike(articleId, isLiked);
      if (likeState !== undefined) patchDetail(queryClient, articleId, (detail) => ({ ...detail, likeCount: likeState.likeCount }));
    },
  );
}

/** 관심 있어요 누름·풀기 > 알림 막대 > 누른 경우 알림 권한·기기 등록 */
export async function setArticleFollow(queryClient: QueryClient, articleId: string, isFollowing: boolean): Promise<void> {
  const isApplied = await applyWithRollback(
    queryClient,
    articleId,
    (detail) => ({ ...detail, viewer: { ...(detail.viewer ?? NOTHING_PRESSED), isFollowing } }),
    () => saveArticleFollow(articleId, isFollowing),
  );
  if (!isApplied) return;
  showSbToast(isFollowing ? ARTICLE_REACTION_TEXTS.followedMessage : ARTICLE_REACTION_TEXTS.unfollowedMessage);
  if (isFollowing) await enableAccountAlertPush(queryClient); // (새 소식 알림을 받을 기기, #426)
}

/** 좋아요 반영한 상세: 이미 그 상태면 그대로, 아니면 숫자 ±1 (0 아래로 내리지 않음) */
export function toDetailWithLike(detail: ArticleDetail, isLiked: boolean): ArticleDetail {
  const viewer = detail.viewer ?? NOTHING_PRESSED;
  if (viewer.isLiked === isLiked) return detail;
  const likeCount = detail.likeCount === undefined ? undefined : Math.max(detail.likeCount + (isLiked ? 1 : -1), 0);
  return { ...detail, likeCount, viewer: { ...viewer, isLiked } };
}

/** 진행 중 조회 취소(옛 값이 덮지 않게) > 낙관적 적용 > 요청 > 실패면 이전 값 > 서버 값으로 다시 받기 (성공·실패 공통) */
async function applyWithRollback(
  queryClient: QueryClient,
  articleId: string,
  toNextDetail: (detail: ArticleDetail) => ArticleDetail,
  sendToServer: () => Promise<void>,
): Promise<boolean> {
  const queryKey = toArticleDetailQueryKey(articleId);
  await queryClient.cancelQueries({ queryKey });
  const previousDetail = queryClient.getQueryData<ArticleDetail>(queryKey);
  patchDetail(queryClient, articleId, toNextDetail);
  try {
    await sendToServer();
    return true;
  } catch (error) {
    queryClient.setQueryData(queryKey, previousDetail);
    const failure = toAppFailure(error);
    showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
    return false;
  } finally {
    void queryClient.invalidateQueries({ queryKey });
  }
}

function patchDetail(queryClient: QueryClient, articleId: string, toNextDetail: (detail: ArticleDetail) => ArticleDetail): void {
  queryClient.setQueryData<ArticleDetail>(toArticleDetailQueryKey(articleId), (detail) => (detail === undefined ? detail : toNextDetail(detail)));
}
