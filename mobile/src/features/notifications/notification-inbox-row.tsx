import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import {
  type SbColors,
  SbBadgeRow,
  SbIconButton,
  SbKindIconTile,
  SbPressable,
  SbText,
  sbMaximumLines,
  sbSize,
  sbSpacing,
  toSbArticleTitleColor,
  useSbStyles,
  useSbTheme,
} from '@/design';

import { NOTIFICATION_FEEDBACK_TEXTS } from './notification-feedback-texts';
import type { NotificationInboxRowView } from './notification-inbox-view';

interface NotificationInboxRowProps {
  rowView: NotificationInboxRowView;
  onPress: () => void;
  onFeedbackPress?: () => void;
}

/**
 * 알림함 한 줄 (#124 시안 A): 종류 아이콘 타일(새 글 점) | 제목 + 시각 > 설명 2줄 > 지표 배지(공지는 고정 + 날짜) + 아래 구분선
 * 새 글은 행 바탕을 옅게 칠하고 제목을 진하게, 본 글은 제목을 흐리게 (읽은 소식과 같은 색)
 * onFeedbackPress 가 있으면(긴급 알림) 오른쪽 아래 관련 없어요 버튼 (#165, 행 누름과 따로, 44pt)
 */
export function NotificationInboxRow({ rowView, onPress, onFeedbackPress }: NotificationInboxRowProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isNotice = rowView.kind === 'NOTICE';
  return (
    <View>
      <SbPressable accessibilityLabel={rowView.accessibilityLabel} onPress={onPress} feedback="dim">
        <View style={[styles.row, rowView.isNew && styles.unreadRow]}>
          <SbKindIconTile iconName={rowView.icon.iconName} tone={rowView.icon.tone} hasUnreadDot={rowView.isNew} />
          <View style={[styles.content, onFeedbackPress !== undefined && styles.contentWithFeedback]}>
            <View style={styles.titleLine}>
              <View style={styles.title}>
                <SbText variant="rowTitle" color={toSbArticleTitleColor(colors, !rowView.isNew)} numberOfLines={sbMaximumLines.compactTitle}>
                  {rowView.title}
                </SbText>
              </View>
              {!isNotice && renderTimeLabel()}
            </View>
            {rowView.detail.length > 0 && (
              <SbText variant="caption" color={colors.tertiaryLabel} numberOfLines={sbMaximumLines.compactTitle}>
                {rowView.detail}
              </SbText>
            )}
            {(rowView.badges.length > 0 || isNotice) && (
              <View style={styles.metaLine}>
                {rowView.isPinned && (
                  <View style={styles.pinned}>
                    <MaterialIcons name="push-pin" size={sbSize.rowIcon} color={colors.urgent} />
                    <SbText variant="capsLabel" color={colors.urgent}>
                      고정
                    </SbText>
                  </View>
                )}
                <SbBadgeRow badges={rowView.badges} />
                {isNotice && renderTimeLabel()}
              </View>
            )}
          </View>
        </View>
      </SbPressable>
      {onFeedbackPress !== undefined && (
        <View style={styles.feedbackButton}>
          <SbIconButton
            iconName="thumb-down-off-alt"
            tone="quiet"
            accessibilityLabel={NOTIFICATION_FEEDBACK_TEXTS.inboxButtonAccessibilityLabel(rowView.title)}
            onPress={onFeedbackPress}
          />
        </View>
      )}
    </View>
  );

  function renderTimeLabel() {
    return (
      <SbText variant="timeLabel" color={colors.tertiaryLabel} numberOfLines={sbMaximumLines.singleLine}>
        {rowView.timeLabel}
      </SbText>
    );
  }
}

const createStyles = (colors: SbColors) =>
  StyleSheet.create({
    row: { flexDirection: 'row', gap: sbSpacing.compact, paddingLeft: sbSpacing.pageHorizontal, paddingTop: sbSpacing.rowVertical },
    unreadRow: { backgroundColor: colors.unreadRowBackground },
    content: {
      flex: 1,
      gap: sbSpacing.extraSmall,
      paddingRight: sbSpacing.pageHorizontal,
      paddingBottom: sbSpacing.rowVertical,
      borderBottomWidth: StyleSheet.hairlineWidth,
      borderBottomColor: colors.separator,
    },
    titleLine: { flexDirection: 'row', alignItems: 'baseline', gap: sbSpacing.small },
    title: { flex: 1 },
    metaLine: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: sbSpacing.extraSmall, paddingTop: sbSpacing.hairline },
    pinned: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.hairline },
    // 관련 없어요 버튼 자리 (오른쪽 아래, 지표 배지 줄 옆)
    contentWithFeedback: { paddingRight: sbSize.minimumTouchTarget },
    feedbackButton: { position: 'absolute', right: 0, bottom: 0 },
  });
