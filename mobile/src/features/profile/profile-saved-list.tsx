import { toAppFailure } from '@/core/error/app-failure';
import { SbEmptyState, SbInlineErrorState, SbLoadingSkeleton } from '@/design';

import { SAVED_ARTICLE_TEXTS } from '../saved-articles/saved-article-texts';
import { useSavedArticleList } from '../saved-articles/use-saved-articles';
import { ProfileArticleCards } from './profile-article-cards';
import { ProfileMoreButton } from './profile-more-button';
import { useVisibleCount } from './use-visible-count';

const SKELETON_ROW_COUNT = 3;

/** 프로필 > 저장: 로딩 / 오류 / 빈 상태 / 최신 저장순 카드 (카드의 북마크로 풀기) */
export function ProfileSavedList() {
  const { itemsQuery, items, isEmpty } = useSavedArticleList();
  const { visibleCount, hasMore, showMore } = useVisibleCount(items.length);

  if (itemsQuery.isError && items.length === 0) {
    const failure = toAppFailure(itemsQuery.error);
    return <SbInlineErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => itemsQuery.refetch()} />;
  }
  if (isEmpty) {
    return <SbEmptyState title={SAVED_ARTICLE_TEXTS.emptyTitle} description={SAVED_ARTICLE_TEXTS.emptyDescription} illustration="feedEmpty" />;
  }
  if (itemsQuery.isPending) return <SbLoadingSkeleton variant="articleRows" rowCount={SKELETON_ROW_COUNT} />;
  return (
    <>
      <ProfileArticleCards items={items.slice(0, visibleCount)} />
      {hasMore && <ProfileMoreButton onPress={showMore} />}
    </>
  );
}
