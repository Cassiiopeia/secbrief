import type { InterestTag } from '@/data/models/alert-interest';
import { SbSubscribePill } from '@/design';

import { PermissionDeniedNotice } from '../notifications/permission-denied-notice';
import { PERMISSION_DENIED_NOTICE, SUBSCRIBE_PILL_LABELS, toSubscribePillAccessibilityLabel } from './interest-subscription-texts';
import { useInterestPermissionNotice, useInterestSubscription } from './use-interest-subscription';

/** 알림 받기 알약 (#128): 관심 기술 1개 켜기·끄기. 카탈로그에 없는 태그면 그리지 않음 */
export function InterestSubscribePill({ tag }: { tag: InterestTag }) {
  const subscription = useInterestSubscription(tag);
  if (!subscription.isAvailable) return null;
  return (
    <SbSubscribePill
      label={subscription.isSubscribed ? SUBSCRIBE_PILL_LABELS.on : SUBSCRIBE_PILL_LABELS.off}
      isOn={subscription.isSubscribed}
      accessibilityLabel={toSubscribePillAccessibilityLabel(subscription.tagName)}
      onPress={subscription.toggle}
    />
  );
}

/** 권한 없이 켰을 때 안내 줄 (e-2): 관심 기술에 넣었음 + 설정 열기 (누르면 닫음). 그 밖에는 그리지 않음 */
export function InterestPermissionNotice() {
  const notice = useInterestPermissionNotice();
  if (!notice.isVisible) return null;
  return (
    <PermissionDeniedNotice
      message={PERMISSION_DENIED_NOTICE.message}
      actionLabel={PERMISSION_DENIED_NOTICE.actionLabel}
      onOpenSettings={notice.dismiss}
    />
  );
}
