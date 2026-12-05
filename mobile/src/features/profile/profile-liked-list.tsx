import { toAppFailure } from '@/core/error/app-failure';
import { SbEmptyState, SbInlineErrorState, SbLoadingSkeleton } from '@/design';

import { ProfileArticleCards } from './profile-article-cards';
import { ProfileMoreButton } from './profile-more-button';
import { PROFILE_TEXTS } from './profile-texts';
import { useLikedArticles } from './use-liked-articles';

const SKELETON_ROW_COUNT = 3;

/** 프로필 > 좋아요: 로딩 / 오류 / 빈 상태 / 카드 + 다음 쪽 */
export function ProfileLikedList() {
  const likedQuery = useLikedArticles();
  if (likedQuery.isPending) return <SbLoadingSkeleton variant="articleRows" rowCount={SKELETON_ROW_COUNT} />;
  if (likedQuery.data === undefined) {
    const failure = toAppFailure(likedQuery.error);
    return <SbInlineErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => likedQuery.refetch()} />;
  }
  const items = likedQuery.data.pages.flatMap((page) => page.items);
  if (items.length === 0) {
    return <SbEmptyState title={PROFILE_TEXTS.likedEmptyTitle} description={PROFILE_TEXTS.likedEmptyDescription} illustration="feedEmpty" />;
  }
  return (
    <>
      <ProfileArticleCards items={items} />
      {likedQuery.hasNextPage && <ProfileMoreButton onPress={() => void likedQuery.fetchNextPage()} />}
    </>
  );
}
