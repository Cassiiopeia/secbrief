import { router } from 'expo-router';
import { useState } from 'react';
import { ScrollView, StyleSheet } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import { SbEmptyState, SbErrorState, SbLoadingSkeleton, SbScreen, SbScreenHeader, sbSpacing } from '@/design';

import { READ_ARTICLE_MAXIMUM_COUNT } from '../articles/read-article-ids';
import { APP_ROUTES } from '../navigation/app-routes';
import { goBackOrHome } from '../navigation/go-back-or-home';
import { ProfileArticleCards } from './profile-article-cards';
import { ProfileMoreButton } from './profile-more-button';
import { PROFILE_TEXTS } from './profile-texts';
import { useRecentArticles } from './use-recent-articles';

// 한 번에 더 받는 건수
const RECENT_STEP_COUNT = 20;
const SKELETON_ROW_COUNT = 6;

/** 최근 본 소식 모두 보기 (/profile/recent): 최근 순 카드 + 더 보기. 로딩 / 오류(에러 코드) / 빈 상태 */
export function RecentArticlesScreen() {
  const [maximumCount, setMaximumCount] = useState(RECENT_STEP_COUNT);
  const { itemsQuery, items, totalCount, isEmpty } = useRecentArticles(maximumCount);
  const hasMore = totalCount > maximumCount;

  return (
    <SbScreen>
      <SbScreenHeader title={PROFILE_TEXTS.recentTitle} backAccessibilityLabel={PROFILE_TEXTS.backAccessibilityLabel} onBackPress={goBackOrHome} />
      <ScrollView contentContainerStyle={styles.content}>{renderContent()}</ScrollView>
    </SbScreen>
  );

  function renderContent() {
    if (isEmpty) {
      return <SbEmptyState title={PROFILE_TEXTS.recentEmptyTitle} description={PROFILE_TEXTS.recentEmptyDescription} illustration="feedEmpty" actionLabel={PROFILE_TEXTS.recentEmptyActionLabel} onActionPress={() => router.push(APP_ROUTES.news)} />;
    }
    if (itemsQuery.isError && items.length === 0) {
      const failure = toAppFailure(itemsQuery.error);
      return <SbErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => itemsQuery.refetch()} />;
    }
    if (itemsQuery.isPending) return <SbLoadingSkeleton variant="articleRows" rowCount={SKELETON_ROW_COUNT} />;
    return (
      <>
        <ProfileArticleCards items={items} isReadDimmed={false} />
        {hasMore && <ProfileMoreButton onPress={() => setMaximumCount((count) => Math.min(count + RECENT_STEP_COUNT, READ_ARTICLE_MAXIMUM_COUNT))} />}
      </>
    );
  }
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
});
