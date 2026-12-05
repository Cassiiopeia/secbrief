// React Query 캐시 키: 기사 상세 (뒤에 기사 id)
export const ARTICLE_DETAIL_QUERY_KEY = ['articles', 'detail'] as const;

export function toArticleDetailQueryKey(articleId: string) {
  return [...ARTICLE_DETAIL_QUERY_KEY, articleId] as const;
}
