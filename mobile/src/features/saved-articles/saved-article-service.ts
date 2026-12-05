/**
 * 저장·저장 풀기 (#127·#240): 화면의 저장 목록을 먼저 바꾸고(낙관적) > 계정에 요청 > 실패하면 되돌리고 알림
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
  const nextSavedArticles = toSavedArticlesWith(savedArticles, { articleId, savedAt: new Date().toISOString() });
  const isApplied = await applyWithRollback(queryClient, savedArticles, nextSavedArticles, () => saveAccountSavedArticle(articleId));
  if (!isApplied) return;
  sendUsageEvent('ARTICLE_SAVE');
  showSbToast(SAVED_ARTICLE_TEXTS.savedMessage);
}

/** 저장 풀기 > 되돌리기 알림 */
export async function unsaveArticle(queryClient: QueryClient, articleId: string): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  const removedEntry = savedArticles?.find((savedArticle) => savedArticle.articleId === articleId);
  if (savedArticles === undefined || removedEntry === undefined) return;
  const nextSavedArticles = toSavedArticlesWithout(savedArticles, articleId);
  const isApplied = await applyWithRollback(queryClient, savedArticles, nextSavedArticles, () => deleteAccountSavedArticle(articleId));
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
  const nextSavedArticles = [...toSavedArticlesWith(savedArticles, entry)].sort((left, right) => Date.parse(right.savedAt) - Date.parse(left.savedAt));
  const isApplied = await applyWithRollback(queryClient, savedArticles, nextSavedArticles, () => saveAccountSavedArticle(entry.articleId));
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

/** 낙관적 적용: 캐시 > 계정 요청 > 실패면 이전 목록으로 되돌리고 알림. 돌려주는 값: 끝까지 적용됐는지 */
async function applyWithRollback(
  queryClient: QueryClient,
  previousSavedArticles: SavedArticleEntry[],
  nextSavedArticles: SavedArticleEntry[],
  sendToAccount: () => Promise<void>,
): Promise<boolean> {
  queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, nextSavedArticles);
  try {
    await sendToAccount();
    return true;
  } catch (error) {
    queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, previousSavedArticles);
    showFailureToast(error);
    return false;
  }
}

function showFailureToast(error: unknown): void {
  const failure = toAppFailure(error);
  showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
}
