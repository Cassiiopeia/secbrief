import { router } from 'expo-router';

import { toAppFailure } from '@/core/error/app-failure';
import { SbEmptyState, SbInlineErrorState, SbListRow, SbLoadingSkeleton, SbRowGroup, SbSwitchRow } from '@/design';

import { ProfileCveSubscriptionList } from '../cve-subscription/profile-cve-subscription-list';
import { toArticleDetailRoute } from '../navigation/app-routes';
import { PROFILE_TEXTS } from './profile-texts';
import { toFollowedStoryRowView } from './profile-view';
import { useFollowedStories, useFollowedStoryAlert } from './use-followed-stories';

const SKELETON_ROW_COUNT = 3;

/** 프로필 > 관심 사안: 사안 목록 + 아래 변경 알림 받는 CVE (#327) */
export function ProfileFollowedList() {
  return (
    <>
      <FollowedStoryList />
      <ProfileCveSubscriptionList />
    </>
  );
}

/** 로딩 / 오류 / 빈 상태 / 새 소식 알림 스위치 > 사안 행 (누르면 따라간 기사) */
function FollowedStoryList() {
  const storiesQuery = useFollowedStories();
  const { isEnabled, setIsEnabled } = useFollowedStoryAlert();
  if (storiesQuery.isPending) return <SbLoadingSkeleton variant="listRows" rowCount={SKELETON_ROW_COUNT} />;
  if (storiesQuery.data === undefined) {
    const failure = toAppFailure(storiesQuery.error);
    return <SbInlineErrorState message={failure.userMessage} errorCode={failure.errorCode} onRetry={() => storiesQuery.refetch()} />;
  }
  if (storiesQuery.data.length === 0) {
    return <SbEmptyState title={PROFILE_TEXTS.followedEmptyTitle} description={PROFILE_TEXTS.followedEmptyDescription} illustration="feedEmpty" />;
  }
  return (
    <SbRowGroup>
      {isEnabled !== undefined && (
        <SbSwitchRow
          title={PROFILE_TEXTS.followedAlertTitle}
          detail={PROFILE_TEXTS.followedAlertDetail}
          isOn={isEnabled}
          accessibilityLabel={`${PROFILE_TEXTS.followedAlertTitle}, ${PROFILE_TEXTS.followedAlertDetail}`}
          onToggled={setIsEnabled}
        />
      )}
      {storiesQuery.data.map((story) => {
        const rowView = toFollowedStoryRowView(story);
        return (
          <SbListRow
            key={story.articleId}
            title={rowView.title}
            detail={rowView.detail}
            trailingLabel={rowView.newsLabel}
            trailingIconName="chevron-right"
            accessibilityLabel={rowView.accessibilityLabel}
            onPress={() => router.push(toArticleDetailRoute(story.articleId))}
          />
        );
      })}
    </SbRowGroup>
  );
}
