import { StyleSheet, View } from 'react-native';

import { type SbColors, SbPickButton, SbText, sbRadius, sbSpacing, useSbStyles, useSbTheme } from '@/design';

import { NotificationFeedbackSheet } from './notification-feedback-sheet';
import { NOTIFICATION_FEEDBACK_TEXTS } from './notification-feedback-texts';
import { useNotificationFeedback } from './use-notification-feedback';

/**
 * 알림 상세 아래 피드백 줄 (#165): 질문 > 도움됐어요 · 관련 없어요 (고른 쪽이 채워짐), 관련 없어요는 사유 시트
 * 긴급 알림·아침 요약 상세가 함께 씀 (공지는 없음)
 */
export function NotificationFeedbackBar({ notificationId }: { notificationId: number }) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const feedback = useNotificationFeedback(notificationId);
  return (
    <View style={styles.outer}>
      <View style={styles.card}>
        <View accessibilityRole="header">
          <SbText variant="rowTitle" color={colors.label}>
            {NOTIFICATION_FEEDBACK_TEXTS.barTitle}
          </SbText>
        </View>
        <View style={styles.buttons}>
          <SbPickButton
            label={NOTIFICATION_FEEDBACK_TEXTS.helpfulLabel}
            isPicked={feedback.sentKind === 'HELPFUL'}
            onPress={feedback.sendHelpful}
          />
          <SbPickButton
            label={NOTIFICATION_FEEDBACK_TEXTS.notRelevantLabel}
            isPicked={feedback.sentKind === 'NOT_RELEVANT'}
            onPress={feedback.openReasons}
          />
        </View>
      </View>
      <NotificationFeedbackSheet feedback={feedback} />
    </View>
  );
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    outer: {
      paddingHorizontal: sbSpacing.pageHorizontal,
      paddingTop: sbSpacing.large,
    },
    card: {
      gap: sbSpacing.compact,
      padding: sbSpacing.medium,
      borderRadius: sbRadius.tile,
      backgroundColor: colors.surface,
    },
    buttons: { flexDirection: 'row', flexWrap: 'wrap', gap: sbSpacing.small },
  });
