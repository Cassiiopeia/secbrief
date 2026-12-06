import { useQuery, useQueryClient } from '@tanstack/react-query';

import type { SavedArticleEntry } from '@/data/models/saved-article';
import { playSbHaptic } from '@/design';

import { useCanReadServerAccount, useSignedInAccount } from '../account/account-session';
import { runWhenSignedIn } from '../account/sign-in-gate';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY, SAVED_ARTICLE_ITEMS_QUERY_KEY } from './saved-article-query-keys';
import { fetchSavedArticleEntries, fetchSavedArticleItems, saveArticle, unsaveArticle } from './saved-article-service';

const NO_SAVED_ARTICLES: SavedArticleEntry[] = [];

/** 계정 저장 목록 (최신 저장이 앞, 앱이 직접 바꿔 다시 묻지 않음). 로그아웃이면 빈 목록 (#240: 기기에 저장하지 않음) */
export function useSavedArticleEntries(): { savedArticles: SavedArticleEntry[]; isLoaded: boolean } {
  const isSignedIn = useSignedInAccount() !== undefined;
  const canReadServerAccount = useCanReadServerAccount();
  const entriesQuery = useQuery({
    queryKey: SAVED_ARTICLE_ENTRIES_QUERY_KEY,
    queryFn: fetchSavedArticleEntries,
    staleTime: QUERY_STALE_MILLISECONDS.manual,
    enabled: canReadServerAccount,
  });
  if (!isSignedIn) return { savedArticles: NO_SAVED_ARTICLES, isLoaded: true };
  return { savedArticles: entriesQuery.data ?? NO_SAVED_ARTICLES, isLoaded: entriesQuery.isSuccess };
}

/** 저장 상태와 바꾸는 함수 (상세 북마크·목록 카드 공통, 누를 때 가벼운 햅틱, 로그아웃이면 로그인 뒤 저장) */
export function useArticleSaveToggle(articleId: string) {
  const queryClient = useQueryClient();
  const { savedArticles } = useSavedArticleEntries();
  const isSaved = savedArticles.some((savedArticle) => savedArticle.articleId === articleId);
  return {
    isSaved,
    toggleSave: () => {
      playSbHaptic('light');
      if (isSaved) void unsaveArticle(queryClient, articleId);
      else runWhenSignedIn({ kind: 'SAVE', articleId, run: () => saveArticle(queryClient, articleId) });
    },
  };
}

/** 저장한 소식 카드: 보이는 순서·행은 지금 저장 목록 기준 (풀면 바로 빠지고 되돌리면 다시 보임) */
export function useSavedArticleList() {
  const { savedArticles, isLoaded } = useSavedArticleEntries();
  const itemsQuery = useQuery({
    queryKey: SAVED_ARTICLE_ITEMS_QUERY_KEY,
    queryFn: fetchSavedArticleItems,
    staleTime: QUERY_STALE_MILLISECONDS.live,
    enabled: useCanReadServerAccount(),
  });
  const itemById = new Map((itemsQuery.data ?? []).map((item) => [item.id, item]));
  const items = savedArticles.flatMap((savedArticle) => {
    const item = itemById.get(savedArticle.articleId);
    return item === undefined ? [] : [item];
  });
  return { itemsQuery, items, isEmpty: isLoaded && savedArticles.length === 0 };
}
