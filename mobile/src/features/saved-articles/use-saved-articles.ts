import { useQuery, useQueryClient } from '@tanstack/react-query';

import type { SavedArticleWithItem } from '@/data/mappers/account-mapper';
import type { BriefingItem } from '@/data/models/briefing-item';
import type { SavedArticleEntry } from '@/data/models/saved-article';
import { fetchAccountSavedArticles, fetchArticlesByIds } from '@/data/sources/saved-article-source';
import { readStoredSavedArticles, saveStoredSavedArticles } from '@/data/sources/saved-article-storage';
import { playSbHaptic } from '@/design';

import { useSignedInAccount } from '../account/account-session';
import { runWhenSignedIn } from '../account/sign-in-gate';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY, SAVED_ARTICLE_ITEMS_QUERY_KEY } from './saved-article-query-keys';
import { saveArticle, unsaveArticle } from './saved-article-service';

const NO_SAVED_ARTICLES: SavedArticleEntry[] = [];

/** 기기 저장 목록 (최신 저장이 앞, 앱이 직접 바꿔 다시 묻지 않음) */
export function useSavedArticleEntries(): { savedArticles: SavedArticleEntry[]; isLoaded: boolean } {
  const entriesQuery = useQuery({ queryKey: SAVED_ARTICLE_ENTRIES_QUERY_KEY, queryFn: readStoredSavedArticles, staleTime: QUERY_STALE_MILLISECONDS.manual });
  return { savedArticles: entriesQuery.data ?? NO_SAVED_ARTICLES, isLoaded: entriesQuery.isSuccess };
}

/** 저장 상태와 바꾸는 함수 (상세 북마크·저장한 소식 행 공통, 누를 때 가벼운 햅틱, 로그아웃이면 로그인 뒤 저장) */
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

/**
 * 저장한 소식 카드 (#127 M4): 로그인 > GET /me/saved-articles (받은 저장 목록으로 기기 사본도 맞춤), 비로그인 > 기기 목록 + 기사 묶음
 * 보이는 순서·행은 지금 기기 목록 기준 (풀면 바로 빠지고 되돌리면 다시 보임: 카드는 받은 것을 다시 씀)
 */
export function useSavedArticleList() {
  const queryClient = useQueryClient();
  const isSignedIn = useSignedInAccount() !== undefined;
  const { savedArticles, isLoaded } = useSavedArticleEntries();
  const itemsQuery = useQuery({
    queryKey: [...SAVED_ARTICLE_ITEMS_QUERY_KEY, isSignedIn ? 'account' : 'device'],
    queryFn: async (): Promise<BriefingItem[]> => {
      if (!isSignedIn) return fetchArticlesByIds((await readStoredSavedArticles()).map((savedArticle) => savedArticle.articleId));
      const accountSavedArticles = await fetchAccountSavedArticles();
      const accountEntries = accountSavedArticles.map(toSavedArticleEntry);
      await saveStoredSavedArticles(accountEntries);
      queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, accountEntries);
      return accountSavedArticles.map((savedArticle) => savedArticle.item);
    },
    staleTime: QUERY_STALE_MILLISECONDS.live,
    enabled: isLoaded,
  });
  const itemById = new Map((itemsQuery.data ?? []).map((item) => [item.id, item]));
  const items = savedArticles.flatMap((savedArticle) => {
    const item = itemById.get(savedArticle.articleId);
    return item === undefined ? [] : [item];
  });
  return { itemsQuery, items, isEmpty: isLoaded && savedArticles.length === 0 };
}

function toSavedArticleEntry(savedArticle: SavedArticleWithItem): SavedArticleEntry {
  return { articleId: savedArticle.item.id, savedAt: savedArticle.savedAt };
}
