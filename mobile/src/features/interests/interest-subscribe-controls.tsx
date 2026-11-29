import { Linking, StyleSheet, View } from 'react-native';

import type { InterestTag } from '@/data/models/alert-interest';
import { type SbColors, SbPressable, SbSubscribePill, SbText, sbRadius, sbSpacing, useSbStyles, useSbTheme } from '@/design';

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
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const notice = useInterestPermissionNotice();
  if (!notice.isVisible) return null;
  const onOpenSettingsPressed = () => {
    notice.dismiss();
    void Linking.openSettings();
  };
  return (
    <View style={styles.outer}>
      <View style={styles.notice}>
        <View style={styles.message}>
          <SbText variant="caption" color={colors.secondaryLabel}>
            {PERMISSION_DENIED_NOTICE.message}
          </SbText>
        </View>
        <SbPressable accessibilityLabel={PERMISSION_DENIED_NOTICE.actionLabel} onPress={onOpenSettingsPressed} feedback="dim">
          <View style={styles.action}>
            <SbText variant="button" color={colors.label}>
              {PERMISSION_DENIED_NOTICE.actionLabel}
            </SbText>
          </View>
        </SbPressable>
      </View>
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    outer: { paddingHorizontal: sbSpacing.tileHorizontal, paddingBottom: sbSpacing.small },
    notice: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.small,
      paddingLeft: sbSpacing.compact,
      borderRadius: sbRadius.button,
      backgroundColor: colors.surface,
    },
    message: { flex: 1, paddingVertical: sbSpacing.compact },
    action: { paddingHorizontal: sbSpacing.compact, paddingVertical: sbSpacing.compact },
  });
