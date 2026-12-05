/** 저장한 소식 1건 (#127): 기사 id + 저장 시각(ISO-8601 UTC) */
export interface SavedArticleEntry {
  articleId: string;
  savedAt: string;
}

// 저장 최대 개수 (서버 SAVED_ARTICLE_LIMIT_EXCEEDED 와 같은 값)
export const MAXIMUM_SAVED_ARTICLE_COUNT = 300;

/** 저장 목록에 한 건 넣기: 이미 있으면 그대로, 없으면 맨 앞 (최신 저장순) */
export function toSavedArticlesWith(savedArticles: SavedArticleEntry[], entry: SavedArticleEntry): SavedArticleEntry[] {
  if (savedArticles.some((savedArticle) => savedArticle.articleId === entry.articleId)) return savedArticles;
  return [entry, ...savedArticles];
}

/** 저장 목록에서 한 건 빼기 */
export function toSavedArticlesWithout(savedArticles: SavedArticleEntry[], articleId: string): SavedArticleEntry[] {
  return savedArticles.filter((savedArticle) => savedArticle.articleId !== articleId);
}

/** 저장 한도에 닿았는지 (새로 넣을 수 없음) */
export function isSavedArticleLimitReached(savedArticles: SavedArticleEntry[]): boolean {
  return savedArticles.length >= MAXIMUM_SAVED_ARTICLE_COUNT;
}

/** 저장 시각 최신순 정렬 (같은 시각은 원래 순서) */
export function toNewestSavedFirst(savedArticles: SavedArticleEntry[]): SavedArticleEntry[] {
  return [...savedArticles].sort((left, right) => Date.parse(right.savedAt) - Date.parse(left.savedAt));
}
