import { router } from 'expo-router';

import { toAppFailure } from '@/core/error/app-failure';
import { SbEmptyState, SbInlineErrorState, SbListRow, SbLoadingSkeleton, SbRowGroup, SbSwitchRow } from '@/design';

import { ProfileCveSubscriptionList } from '../cve-subscription/profile-cve-subscription-list';
import { useCveSubscriptions } from '../cve-subscription/use-cve-subscription';
import { toArticleDetailRoute } from '../navigation/app-routes';
import { useIsAccountAlertPushBlocked } from '../notifications/account-alert-push';
import { PermissionDeniedNotice } from '../notifications/permission-denied-notice';
import { PROFILE_TEXTS } from './profile-texts';
import { toFollowedStoryRowView } from './profile-view';
import { useFollowedStories, useFollowedStoryAlert } from './use-followed-stories';

const SKELETON_ROW_COUNT = 3;

/** 프로필 > 관심 사안: (알림 권한 안내) + 사안 목록 + 아래 변경 알림 받는 CVE (#327) */
export function ProfileFollowedList() {
  const isPushBlocked = useIsAccountAlertPushBlocked();
  const followedCount = useFollowedStories().data?.length ?? 0;
  const subscribedCveCount = useCveSubscriptions().data?.length ?? 0;
  return (
    <>
      {isPushBlocked && followedCount + subscribedCveCount > 0 && <PermissionDeniedNotice />}
      <FollowedStoryList />
      <ProfileCveSubscriptionList />
    </>
  );
}

/** 로딩 / 오류 / 빈 상태 / 새 소식 알림 스위치 > 사안 행 (누르면 따라간 기사) */
function FollowedStoryList() {
  const storiesQuery = useFollowedStories();
  const { isEnabled, setIsEnabled } = useFollowedStoryAlert();
  const isPushBlocked = useIsAccountAlertPushBlocked();
  const alertDetail = isPushBlocked ? PROFILE_TEXTS.followedAlertBlockedDetail : PROFILE_TEXTS.followedAlertDetail;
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
          detail={alertDetail}
          isOn={isEnabled}
          accessibilityLabel={`${PROFILE_TEXTS.followedAlertTitle}, ${alertDetail}`}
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
