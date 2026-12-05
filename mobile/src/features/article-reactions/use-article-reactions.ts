import { useQueryClient } from '@tanstack/react-query';

import type { ArticleViewer } from '@/data/models/article-detail';
import { playSbHaptic } from '@/design';

import { useSignedInAccount } from '../account/account-session';
import { runWhenSignedIn } from '../account/sign-in-gate';
import { setArticleFollow, setArticleLike } from './article-reaction-service';

/** 상세의 좋아요·관심 있어요 상태와 바꾸는 함수 (로그아웃이면 안 누른 모양, 누르면 로그인 뒤 실행) */
export function useArticleReactions(articleId: string, viewer: ArticleViewer | undefined) {
  const queryClient = useQueryClient();
  const isSignedIn = useSignedInAccount() !== undefined;
  const isLiked = isSignedIn && viewer?.isLiked === true;
  const isFollowing = isSignedIn && viewer?.isFollowing === true;
  return {
    isLiked,
    isFollowing,
    toggleLike: () => {
      playSbHaptic('light');
      runWhenSignedIn({ kind: 'LIKE', articleId, run: () => setArticleLike(queryClient, articleId, !isLiked) });
    },
    // 햅틱은 알약이 함
    toggleFollow: () => runWhenSignedIn({ kind: 'FOLLOW', articleId, run: () => setArticleFollow(queryClient, articleId, !isFollowing) }),
  };
}
