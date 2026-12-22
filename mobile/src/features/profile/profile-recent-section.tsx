import { router } from 'expo-router';

import { toAppFailure } from '@/core/error/app-failure';
import { SbEmptyState, SbHorizontalRail, SbInlineErrorState, SbSectionHeader, sbSize } from '@/design';

import { ArticleFeedItem } from '../articles/article-feed-item';
import { toArticleRowView } from '../articles/article-row-view';
import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { APP_ROUTES } from '../navigation/app-routes';
import { PROFILE_TEXTS } from './profile-texts';
import { useRecentArticles } from './use-recent-articles';

// 프로필에 가로로 보이는 건수
const PROFILE_RECENT_COUNT = 5;

/**
 * 프로필의 최근 본 소식: 가로 5개 + 모두 보기. 기록이 없으면 구역 없음
 * shouldShowEmptyState: 위에 보일 것이 없는 화면(계정 기능 닫힘)에서는 빈 상태를 보임
 */
export function ProfileRecentSection({ shouldShowEmptyState }: { shouldShowEmptyState: boolean }) {
  const { itemsQuery, items, isEmpty } = useRecentArticles(PROFILE_RECENT_COUNT);
  const catalogIndex = useTagCatalogIndex();
  if (isEmpty) {
    if (!shouldShowEmptyState) return null;
    return <SbEmptyState title={PROFILE_TEXTS.recentEmptyTitle} description={PROFILE_TEXTS.recentEmptyDescription} illustration="feedEmpty" actionLabel={PROFILE_TEXTS.recentEmptyActionLabel} onActionPress={() => router.push(APP_ROUTES.news)} />;
  }
  const now = new Date();
  return (
    <>
      <SbSectionHeader
        title={PROFILE_TEXTS.recentTitle}
        action={{
          label: PROFILE_TEXTS.recentAllLabel,
          accessibilityLabel: PROFILE_TEXTS.recentAllAccessibilityLabel,
          onPress: () => router.push(APP_ROUTES.recentArticles),
        }}
      />
      {itemsQuery.isError && items.length === 0 ? (
        <RecentError error={itemsQuery.error} onRetry={() => void itemsQuery.refetch()} />
      ) : (
        <SbHorizontalRail snapItemWidth={sbSize.railCardWidth}>
          {items.map((item) => (
            <ArticleFeedItem key={item.id} rowView={toArticleRowView(item, now, catalogIndex)} presentation="headline" headlineLayout="rail" isReadDimmed={false} />
          ))}
        </SbHorizontalRail>
      )}
    </>
  );
}

function RecentError({ error, onRetry }: { error: unknown; onRetry: () => void }) {
  const failure = toAppFailure(error);
  return <SbInlineErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={onRetry} />;
}
