import { showSbToast } from '@/design';

import { usePullRefresh } from './use-pull-refresh';

/** 소식 목록 조회 결과 중 새로고침 비교에 쓰는 부분 (페이지별 항목 id) */
interface ArticleIdPages {
  pages: { items: { id: string }[] }[];
}

interface RefreshableArticleQuery {
  data?: ArticleIdPages;
  refetch: () => Promise<{ data?: ArticleIdPages }>;
}

/** 페이지들 > 항목 id 목록 */
function toArticleIds(data: ArticleIdPages | undefined): string[] {
  return data?.pages.flatMap((page) => page.items.map((item) => item.id)) ?? [];
}

/** 새로고침 전 id <-> 후 id > 새로 들어온 건수 */
export function countNewArticleIds(beforeIds: string[], afterIds: string[]): number {
  const beforeIdSet = new Set(beforeIds);
  return afterIds.filter((articleId) => !beforeIdSet.has(articleId)).length;
}

/** 새로 들어온 건수 > 알림 막대 문구 (0건이면 없음: 새 글이 있을 때만 알림, #140) */
export function toRefreshResultMessage(newArticleCount: number): string | undefined {
  return newArticleCount > 0 ? `새 소식 ${newArticleCount}건을 가져왔어요` : undefined;
}

/**
 * 소식 목록 당겨서 새로고침: 목록 + (함께 다시 부를 것) > 끝나면 새로 들어온 소식이 있을 때만 '새 소식 N건' 알림 막대 (#140)
 * 처음 목록이 비어 있던 때는 알리지 않음 (전부 새 글로 세지 않게)
 */
export function useArticleListPullRefresh(articleQuery: RefreshableArticleQuery, refetchAlso?: () => Promise<unknown>) {
  return usePullRefresh(async () => {
    const beforeIds = toArticleIds(articleQuery.data);
    const [refreshed] = await Promise.all([articleQuery.refetch(), refetchAlso?.()]);
    if (beforeIds.length === 0) return;
    const message = toRefreshResultMessage(countNewArticleIds(beforeIds, toArticleIds(refreshed.data)));
    if (message !== undefined) showSbToast(message);
  });
}
