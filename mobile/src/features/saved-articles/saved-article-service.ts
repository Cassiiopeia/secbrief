/**
 * 저장·저장 풀기 (#127·#240): 화면의 저장 목록을 먼저 바꾸고(낙관적) > 계정에 요청 > 실패하면 그 글만 되돌리고 알림
 * 성공하면 사용 이벤트 1건 + 알림 막대. 로그아웃 상태의 누름은 로그인 게이트가 먼저 받음 (#239)
 */
import type { QueryClient } from '@tanstack/react-query';

import { SAVED_ARTICLE_LIMIT_EXCEEDED_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import type { BriefingItem } from '@/data/models/briefing-item';
import { type SavedArticleEntry, isSavedArticleLimitReached, toSavedArticlesWith, toSavedArticlesWithout } from '@/data/models/saved-article';
import { deleteAccountSavedArticle, fetchAccountSavedArticles, saveAccountSavedArticle } from '@/data/sources/saved-article-source';
import { sendUsageEvent } from '@/data/sources/usage-event-source';
import { showSbToast } from '@/design';

import { toFailureToastMessage } from '../account/account-texts';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY } from './saved-article-query-keys';
import { SAVED_ARTICLE_TEXTS } from './saved-article-texts';

/** 계정 저장 목록 > id·저장 시각 */
export async function fetchSavedArticleEntries(): Promise<SavedArticleEntry[]> {
  return (await fetchAccountSavedArticles()).map((savedArticle) => ({ articleId: savedArticle.item.id, savedAt: savedArticle.savedAt }));
}

/** 계정 저장 목록 > 기사 카드 */
export async function fetchSavedArticleItems(): Promise<BriefingItem[]> {
  return (await fetchAccountSavedArticles()).map((savedArticle) => savedArticle.item);
}

/** 저장 (이미 저장했으면 할 일 없음, 300개면 안내만) */
export async function saveArticle(queryClient: QueryClient, articleId: string): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  if (savedArticles === undefined || savedArticles.some((savedArticle) => savedArticle.articleId === articleId)) return;
  if (isSavedArticleLimitReached(savedArticles)) {
    showSbToast(toFailureToastMessage(SAVED_ARTICLE_TEXTS.limitReachedMessage, SAVED_ARTICLE_LIMIT_EXCEEDED_ERROR_CODE));
    return;
  }
  const entry = { articleId, savedAt: new Date().toISOString() };
  const isApplied = await applyWithRollback(
    queryClient,
    (current) => toSavedArticlesWith(current, entry),
    (current) => toSavedArticlesWithout(current, articleId),
    () => saveAccountSavedArticle(articleId),
  );
  if (!isApplied) return;
  sendUsageEvent('ARTICLE_SAVE');
  showSbToast(SAVED_ARTICLE_TEXTS.savedMessage);
}

/** 저장 풀기 > 되돌리기 알림 */
export async function unsaveArticle(queryClient: QueryClient, articleId: string): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  const removedEntry = savedArticles?.find((savedArticle) => savedArticle.articleId === articleId);
  if (savedArticles === undefined || removedEntry === undefined) return;
  const isApplied = await applyWithRollback(
    queryClient,
    (current) => toSavedArticlesWithout(current, articleId),
    (current) => toSavedArticlesInSavedOrder(current, removedEntry),
    () => deleteAccountSavedArticle(articleId),
  );
  if (!isApplied) return;
  sendUsageEvent('ARTICLE_UNSAVE');
  showSbToast(SAVED_ARTICLE_TEXTS.unsavedMessage, {
    label: SAVED_ARTICLE_TEXTS.undoLabel,
    onPress: () => void restoreSavedArticle(queryClient, removedEntry),
  });
}

/** 되돌리기: 풀기 전 자리(저장 시각 순)로 (알림 막대 없이) */
async function restoreSavedArticle(queryClient: QueryClient, entry: SavedArticleEntry): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  if (savedArticles === undefined) return;
  const isApplied = await applyWithRollback(
    queryClient,
    (current) => toSavedArticlesInSavedOrder(current, entry),
    (current) => toSavedArticlesWithout(current, entry.articleId),
    () => saveAccountSavedArticle(entry.articleId),
  );
  if (isApplied) sendUsageEvent('ARTICLE_SAVE');
}

/** 저장 목록 (캐시가 있으면 캐시, 없으면 계정에서). 못 받으면 알림 후 undefined */
async function readSavedArticles(queryClient: QueryClient): Promise<SavedArticleEntry[] | undefined> {
  try {
    return await queryClient.ensureQueryData({ queryKey: SAVED_ARTICLE_ENTRIES_QUERY_KEY, queryFn: fetchSavedArticleEntries });
  } catch (error) {
    showFailureToast(error);
    return undefined;
  }
}

/** 저장 시각이 늦은 것부터 되는 자리에 다시 넣기 */
function toSavedArticlesInSavedOrder(savedArticles: SavedArticleEntry[], entry: SavedArticleEntry): SavedArticleEntry[] {
  return [...toSavedArticlesWith(savedArticles, entry)].sort((left, right) => Date.parse(right.savedAt) - Date.parse(left.savedAt));
}

/**
 * 낙관적 적용: 캐시 > 계정 요청 > 실패면 이번 변경만 되돌리고 알림. 돌려주는 값: 끝까지 적용됐는지
 * 적용·되돌리기는 그 순간의 목록 기준 (겹쳐 보낸 다른 글의 결과를 덮지 않게)
 */
async function applyWithRollback(
  queryClient: QueryClient,
  apply: (current: SavedArticleEntry[]) => SavedArticleEntry[],
  revert: (current: SavedArticleEntry[]) => SavedArticleEntry[],
  sendToAccount: () => Promise<void>,
): Promise<boolean> {
  updateSavedArticleCache(queryClient, apply);
  try {
    await sendToAccount();
    return true;
  } catch (error) {
    updateSavedArticleCache(queryClient, revert);
    showFailureToast(error);
    return false;
  }
}

// 캐시에 목록이 있을 때만 바꿈 (로그아웃으로 비워진 캐시는 되살리지 않음)
function updateSavedArticleCache(queryClient: QueryClient, toNext: (current: SavedArticleEntry[]) => SavedArticleEntry[]): void {
  queryClient.setQueryData<SavedArticleEntry[]>(SAVED_ARTICLE_ENTRIES_QUERY_KEY, (current) => (current === undefined ? undefined : toNext(current)));
}

function showFailureToast(error: unknown): void {
  const failure = toAppFailure(error);
  showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
}
