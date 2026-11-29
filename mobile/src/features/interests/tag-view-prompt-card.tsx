import type { InterestTag } from '@/data/models/alert-interest';
import { SbPromptCard } from '@/design';

import { INTEREST_TAG_ALERT_SCOPES, SUBSCRIBE_PILL_LABELS } from './interest-subscription-texts';
import { useInterestSubscription } from './use-interest-subscription';
import { useTagViewPrompt } from './use-tag-view-prompt';

const DISMISS_LABEL = '괜찮아요';

/** 같은 분야·생태계·제품 3번째 볼 때 한 번 안내 카드 (#128 시안 C): 알림 받기 > 바로 켬, 괜찮아요 > 다시 안 보임 */
export function TagViewPromptCard({ tag }: { tag: InterestTag }) {
  const prompt = useTagViewPrompt(tag);
  const subscription = useInterestSubscription(tag);
  if (!prompt.isVisible || !subscription.isAvailable || subscription.isSubscribed) return null;
  return (
    <SbPromptCard
      title={`${subscription.tagName} 새 소식을 알려 드릴까요?`}
      message={`요즘 자주 보셨어요. ${INTEREST_TAG_ALERT_SCOPES[tag.kind]}.`}
      primaryLabel={SUBSCRIBE_PILL_LABELS.off}
      dismissLabel={DISMISS_LABEL}
      onPrimaryPress={() => {
        subscription.toggle();
        prompt.hide(false);
      }}
      onDismissPress={() => prompt.hide(true)}
    />
  );
}
