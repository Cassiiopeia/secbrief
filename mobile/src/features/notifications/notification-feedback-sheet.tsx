import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { router } from 'expo-router';
import { StyleSheet, View } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import { hasAlertInterest } from '@/data/models/alert-interest';
import type {
  NotificationFeedbackInterestLink,
  NotificationFeedbackReason,
  NotificationFeedbackResult,
} from '@/data/models/notification-feedback';
import {
  type SbColors,
  SbBottomSheet,
  SbFilledButton,
  SbLoadingSkeleton,
  SbPressable,
  SbReveal,
  SbText,
  sbSize,
  sbSpacing,
  useSbStyles,
  useSbTheme,
} from '@/design';

import { INTEREST_TAG_KIND_LABELS } from '../interests/interest-subscription-texts';
import { useAlertInterests } from '../interests/use-alert-interests';
import { InterestSubscribePill } from '../interests/interest-subscribe-controls';
import { APP_ROUTES } from '../navigation/app-routes';
import { NOTIFICATION_FEEDBACK_TEXTS, toFeedbackResultGuide } from './notification-feedback-texts';
import type { useNotificationFeedback } from './use-notification-feedback';

// 오른쪽 화살표 크기 (행 끝 "누르면 보냄" 표시)
const CHEVRON_ICON_SIZE = 20;

/**
 * 관련 없어요 시트 (#165): 사유 고르기(행 1번 누름 = 보냄) > 결과 (보내게 한 관심 기술마다 알림 받기 알약, 관심 기술 밖이면 알림 설정)
 * 사유는 서버 목록 그대로, 불러오기 실패는 에러 코드 + 다시 불러오기
 */
export function NotificationFeedbackSheet({ feedback }: { feedback: ReturnType<typeof useNotificationFeedback> }) {
  const { sheetStep } = feedback;
  if (sheetStep.name === 'result') {
    return (
      <SbBottomSheet
        isVisible
        title={NOTIFICATION_FEEDBACK_TEXTS.resultSheetTitle}
        onDismiss={feedback.closeSheet}
        primaryAction={{
          label: NOTIFICATION_FEEDBACK_TEXTS.doneLabel,
          onPress: feedback.closeSheet,
        }}
        dismissAccessibilityLabel={NOTIFICATION_FEEDBACK_TEXTS.closeLabel}>
        <FeedbackResultBody result={sheetStep.result} onSettingsPressed={feedback.closeSheet} />
      </SbBottomSheet>
    );
  }
  return (
    <SbBottomSheet
      isVisible={sheetStep.name === 'reasons'}
      title={NOTIFICATION_FEEDBACK_TEXTS.reasonSheetTitle}
      onDismiss={feedback.closeSheet}
      secondaryAction={{
        label: NOTIFICATION_FEEDBACK_TEXTS.closeLabel,
        onPress: feedback.closeSheet,
      }}
      dismissAccessibilityLabel={NOTIFICATION_FEEDBACK_TEXTS.closeLabel}>
      <ReasonList feedback={feedback} />
    </SbBottomSheet>
  );
}

function ReasonList({ feedback }: { feedback: ReturnType<typeof useNotificationFeedback> }) {
  const { colors } = useSbTheme();
  const { reasonsQuery } = feedback;
  if (reasonsQuery.isPending) return <SbLoadingSkeleton variant="listRows" />;
  if (reasonsQuery.isError) {
    return (
      <View style={styles.failure}>
        <SbText variant="body" color={colors.secondaryLabel}>
          {NOTIFICATION_FEEDBACK_TEXTS.reasonsLoadFailed(toAppFailure(reasonsQuery.error).errorCode)}
        </SbText>
        <SbFilledButton label={NOTIFICATION_FEEDBACK_TEXTS.retryLabel} tone="quiet" onPress={() => reasonsQuery.refetch()} />
      </View>
    );
  }
  return (
    <View role="list">
      {reasonsQuery.data.map((reason, reasonIndex) => (
        <ReasonRow
          key={reason.code}
          reason={reason}
          isLast={reasonIndex === reasonsQuery.data.length - 1}
          isDisabled={feedback.isSending}
          onPress={() => feedback.sendNotRelevant(reason.code)}
        />
      ))}
    </View>
  );
}

function ReasonRow({
  reason,
  isLast,
  isDisabled,
  onPress,
}: {
  reason: NotificationFeedbackReason;
  isLast: boolean;
  isDisabled: boolean;
  onPress: () => void;
}) {
  const { colors } = useSbTheme();
  const themedStyles = useSbStyles(createStyles);
  return (
    <SbPressable accessibilityLabel={reason.label} accessibilityState={{ disabled: isDisabled }} onPress={onPress} feedback="dim">
      <View style={[themedStyles.reasonRow, !isLast && themedStyles.separatedRow]}>
        <View style={styles.reasonLabel}>
          <SbText variant="rowTitle" color={colors.label}>
            {reason.label}
          </SbText>
        </View>
        <MaterialIcons name="chevron-right" size={CHEVRON_ICON_SIZE} color={colors.tertiaryLabel} />
      </View>
    </SbPressable>
  );
}

// 결과: 안내 > 관심 기술 행(이름 + 종류, 오른쪽 알림 받기 알약) 또는 알림 설정 열기
function FeedbackResultBody({ result, onSettingsPressed }: { result: NotificationFeedbackResult; onSettingsPressed: () => void }) {
  const { colors } = useSbTheme();
  const interests = useAlertInterests();
  const guide = toFeedbackResultGuide(result, result.interestLinks.filter((link) => hasAlertInterest(interests, link)).length);
  return (
    <SbReveal>
      <View style={styles.result}>
        <SbText variant="body" color={colors.secondaryLabel}>
          {guide.message}
        </SbText>
        {result.interestLinks.map((link, linkIndex) => (
          <InterestLinkRow key={`${link.kind}:${link.code}`} link={link} isLast={linkIndex === result.interestLinks.length - 1} />
        ))}
        {guide.hasSettingsButton && (
          <SbFilledButton
            label={NOTIFICATION_FEEDBACK_TEXTS.openSettingsLabel}
            trailingIconName="chevron-right"
            tone="quiet"
            onPress={() => {
              onSettingsPressed();
              router.push(APP_ROUTES.settings);
            }}
          />
        )}
      </View>
    </SbReveal>
  );
}

function InterestLinkRow({ link, isLast }: { link: NotificationFeedbackInterestLink; isLast: boolean }) {
  const { colors } = useSbTheme();
  const themedStyles = useSbStyles(createStyles);
  return (
    <View style={[themedStyles.reasonRow, !isLast && themedStyles.separatedRow]}>
      <View style={styles.reasonLabel}>
        <SbText variant="rowTitle" color={colors.label}>
          {link.name}
        </SbText>
        <SbText variant="caption" color={colors.tertiaryLabel}>
          {INTEREST_TAG_KIND_LABELS[link.kind]}
        </SbText>
      </View>
      <InterestSubscribePill tag={link} />
    </View>
  );
}

const styles = StyleSheet.create({
  failure: { gap: sbSpacing.small },
  result: { gap: sbSpacing.small },
  reasonLabel: { flex: 1, gap: sbSpacing.hairline },
});

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    reasonRow: {
      flexDirection: 'row',
      alignItems: 'center',
      gap: sbSpacing.compact,
      minHeight: sbSize.minimumTouchTarget,
      paddingVertical: sbSpacing.compact,
    },
    separatedRow: {
      borderBottomWidth: StyleSheet.hairlineWidth,
      borderBottomColor: colors.separator,
    },
  });
