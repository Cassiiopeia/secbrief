/**
 * 계정 값 > 기기 사본 덮어쓰기 (#127 §4: 기기 사본 = 계정 값의 캐시): 관심 기술·받는 방식·읽음은 기기 저장 + 화면 캐시, 저장 목록은 화면 캐시만 (#240)
 * 로그인 직후(합친 값)와 앱 시작·앞으로 올 때(계정 상태)가 함께 씀
 */
import type { QueryClient } from '@tanstack/react-query';

import type { AccountSyncedState } from '@/data/models/account';
import { saveStoredAlertDigestSettings, saveStoredAlertInterests } from '@/data/sources/alert-interest-storage';
import { saveReadArticleIds } from '@/data/sources/read-article-storage';

import { ARTICLE_DETAIL_QUERY_KEY } from '../article-detail/article-detail-query-key';
import { READ_ARTICLE_IDS_QUERY_KEY } from '../articles/use-read-articles';
import { ALERT_DIGEST_QUERY_KEY, ALERT_INTERESTS_QUERY_KEY } from '../interests/use-alert-interests';
import { SAVED_ARTICLE_ENTRIES_QUERY_KEY, SAVED_ARTICLE_ITEMS_QUERY_KEY } from '../saved-articles/saved-article-query-keys';

/** 기기 저장소 3개 덮어쓰기 > 화면 캐시에 같은 값 (저장 목록 카드는 다시 받음) */
export async function overwriteDeviceCopy(queryClient: QueryClient, state: AccountSyncedState): Promise<void> {
  await Promise.all([
    saveStoredAlertInterests(state.interests),
    saveStoredAlertDigestSettings(state.digest),
    saveReadArticleIds(state.readArticleIds),
  ]);
  queryClient.setQueryData(ALERT_INTERESTS_QUERY_KEY, state.interests);
  queryClient.setQueryData(ALERT_DIGEST_QUERY_KEY, state.digest);
  queryClient.setQueryData(SAVED_ARTICLE_ENTRIES_QUERY_KEY, state.savedArticles);
  queryClient.setQueryData(READ_ARTICLE_IDS_QUERY_KEY, state.readArticleIds);
  void queryClient.invalidateQueries({ queryKey: SAVED_ARTICLE_ITEMS_QUERY_KEY });
  void queryClient.invalidateQueries({ queryKey: ARTICLE_DETAIL_QUERY_KEY }); // (보는 계정 상태가 달라짐)
}
