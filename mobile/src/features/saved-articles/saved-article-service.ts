/**
 * 저장·저장 풀기 (#127 §8): 기기 목록을 먼저 바꾸고(낙관적) > 로그인 중이면 계정에도 > 실패하면 되돌리고 알림
 * 성공하면 사용 이벤트 1건 + 알림 막대(저장한 소식 보기 / 되돌리기), 저장 5건째에 로그인 안내 (평생 1번)
 */
import type { QueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';

import { SAVED_ARTICLE_LIMIT_EXCEEDED_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import {
  type SavedArticleEntry,
  isSavedArticleLimitReached,
  toSavedArticlesWith,
  toSavedArticlesWithout,
} from '@/data/models/saved-article';
import { deleteAccountSavedArticle, saveAccountSavedArticle } from '@/data/sources/saved-article-source';
import { readStoredSavedArticles, saveStoredSavedArticles } from '@/data/sources/saved-article-storage';
import { sendUsageEvent } from '@/data/sources/usage-event-source';
import { showSbToast } from '@/design';

import { readSignedInAccount } from '../account/account-session';
import { toFailureToastMessage } from '../account/account-texts';
import { requestLoginPromptIfDue } from '../account/login-prompt-request';
import { APP_ROUTES } from '../navigation/app-routes';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY } from './saved-article-query-keys';
import { SAVED_ARTICLE_TEXTS } from './saved-article-texts';

/** 저장 (이미 저장했으면 할 일 없음, 300개면 안내만). savedAt 을 주면 그 시각으로 (되돌리기) */
export async function saveArticle(queryClient: QueryClient, articleId: string, savedAt?: string): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  if (savedArticles.some((savedArticle) => savedArticle.articleId === articleId)) return;
  if (isSavedArticleLimitReached(savedArticles)) {
    showSbToast(toFailureToastMessage(SAVED_ARTICLE_TEXTS.limitReachedMessage, SAVED_ARTICLE_LIMIT_EXCEEDED_ERROR_CODE));
    return;
  }
  const nextSavedArticles = toSavedArticlesWith(savedArticles, { articleId, savedAt: savedAt ?? new Date().toISOString() });
  const isApplied = await applyWithRollback(queryClient, savedArticles, nextSavedArticles, () => saveAccountSavedArticle(articleId));
  if (!isApplied) return;
  sendUsageEvent('ARTICLE_SAVE');
  showSbToast(SAVED_ARTICLE_TEXTS.savedMessage, { label: SAVED_ARTICLE_TEXTS.openSavedArticlesLabel, onPress: () => router.push(APP_ROUTES.savedArticles) });
  void requestLoginPromptIfDue({ kind: 'articleSaved', savedArticleCount: nextSavedArticles.length });
}

/** 저장 풀기 > 되돌리기 알림 (누르면 같은 저장 시각으로 다시 저장) */
export async function unsaveArticle(queryClient: QueryClient, articleId: string): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  const removedEntry = savedArticles.find((savedArticle) => savedArticle.articleId === articleId);
  if (removedEntry === undefined) return;
  const nextSavedArticles = toSavedArticlesWithout(savedArticles, articleId);
  const isApplied = await applyWithRollback(queryClient, savedArticles, nextSavedArticles, () => deleteAccountSavedArticle(articleId));
  if (!isApplied) return;
  sendUsageEvent('ARTICLE_UNSAVE');
  showSbToast(SAVED_ARTICLE_TEXTS.unsavedMessage, {
    label: SAVED_ARTICLE_TEXTS.undoLabel,
    onPress: () => void restoreSavedArticle(queryClient, removedEntry),
  });
}

/** 되돌리기: 풀기 전 저장 시각 그대로 (알림 막대·안내 없이) */
async function restoreSavedArticle(queryClient: QueryClient, entry: SavedArticleEntry): Promise<void> {
  const savedArticles = await readSavedArticles(queryClient);
  const nextSavedArticles = [...toSavedArticlesWith(savedArticles, entry)].sort((left, right) => Date.parse(right.savedAt) - Date.parse(left.savedAt));
  const isApplied = await applyWithRollback(queryClient, savedArticles, nextSavedArticles, () => saveAccountSavedArticle(entry.articleId));
  if (isApplied) sendUsageEvent('ARTICLE_SAVE');
}

/** 기기 목록 (캐시가 있으면 캐시, 없으면 기기 저장소) */
async function readSavedArticles(queryClient: QueryClient): Promise<SavedArticleEntry[]> {
  return queryClient.ensureQueryData({ queryKey: SAVED_ARTICLE_ENTRIES_QUERY_KEY, queryFn: readStoredSavedArticles });
}

/**
 * 낙관적 적용: 캐시·기기 저장 > (로그인 중) 계정 요청 > 실패면 이전 목록으로 되돌리고 알림 (에러 코드 포함)
 * 돌려주는 값: 끝까지 적용됐는지
 */
async function applyWithRollback(
  queryClient: QueryClient,
  previousSavedArticles: SavedArticleEntry[],
  nextSavedArticles: SavedArticleEntry[],
  sendToAccount: () => Promise<void>,
): Promise<boolean> {
  queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, nextSavedArticles);
  try {
    await saveStoredSavedArticles(nextSavedArticles);
    if (readSignedInAccount() !== undefined) await sendToAccount();
    return true;
  } catch (error) {
    queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, previousSavedArticles);
    await saveStoredSavedArticles(previousSavedArticles).catch(() => undefined);
    const failure = toAppFailure(error);
    showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
    return false;
  }
}
