import MaterialIcons from '@expo/vector-icons/MaterialIcons';
import { StyleSheet, View } from 'react-native';

import {
  type SbColors,
  SbBadgeRow,
  SbIconButton,
  SbKindIconTile,
  SbPressable,
  SbSwipeRevealRow,
  SbText,
  sbMaximumLines,
  sbSize,
  sbSpacing,
  sbTypography,
  toSbArticleTitleColor,
  useSbFontScale,
  useSbStyles,
  useSbTheme,
} from '@/design';

import type { NotificationInboxRowView } from './notification-inbox-view';
import { NOTIFICATION_ROW_ACTION_TEXTS } from './notification-row-action-texts';

interface NotificationInboxRowProps {
  rowView: NotificationInboxRowView;
  onPress: () => void;
  onMorePress?: () => void;
}

/**
 * 알림함 한 줄 (#124 시안 A): 종류 아이콘 타일(새 글 점) | 제목 + 시각 > 설명 2줄 > 지표 배지(공지는 고정 + 날짜) + 아래 구분선
 * 새 글은 행 바탕을 옅게 칠하고 제목을 진하게, 본 글은 제목을 흐리게 (읽은 소식과 같은 색)
 * onMorePress 가 있으면(긴급 알림) 시각 옆 더보기 버튼(행 누름과 따로, 44pt) + 왼쪽으로 밀면 같은 동작 (#308)
 */
export function NotificationInboxRow({ rowView, onPress, onMorePress }: NotificationInboxRowProps) {
  const { colors } = useSbTheme();
  const styles = useSbStyles(createStyles);
  const isNotice = rowView.kind === 'NOTICE';
  // 큰 글씨는 제목 줄 제한 없음: 묶음 알림 제목 끝의 '외 N건' 이 320pt 1.6배에서 3줄에도 잘림 (#469)
  const titleMaximumLines = useSbFontScale('rowTitle') > 1 ? undefined : sbMaximumLines.compactTitle;
  const renderRowContent = (handleRowPress: () => void) => (
    <View style={styles.surface}>
      <SbPressable accessibilityLabel={rowView.accessibilityLabel} onPress={handleRowPress} feedback="dim">
        <View style={[styles.row, rowView.isNew && styles.unreadRow]}>
          <SbKindIconTile iconName={rowView.icon.iconName} tone={rowView.icon.tone} hasUnreadDot={rowView.isNew} />
          <View style={styles.content}>
            <View style={[styles.titleLine, onMorePress !== undefined && styles.titleLineWithMore]}>
              <View style={styles.title}>
                <SbText variant="rowTitle" color={toSbArticleTitleColor(colors, !rowView.isNew)} numberOfLines={titleMaximumLines}>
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
      {onMorePress !== undefined && (
        <View style={styles.moreButton}>
          <SbIconButton
            iconName="more-horiz"
            tone="quiet"
            accessibilityLabel={NOTIFICATION_ROW_ACTION_TEXTS.moreAccessibilityLabel(rowView.title)}
            onPress={onMorePress}
          />
        </View>
      )}
    </View>
  );
  if (onMorePress === undefined) return renderRowContent(onPress);
  return (
    <SbSwipeRevealRow actionIconName="more-horiz" actionLabel={NOTIFICATION_ROW_ACTION_TEXTS.swipeLabel} onSwipedOpen={onMorePress}>
      {(guardPress) => renderRowContent(guardPress(onPress))}
    </SbSwipeRevealRow>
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
    // 밀 때 뒤의 동작 칸이 비치지 않게
    surface: { backgroundColor: colors.background },
    // 더보기 버튼 자리: 제목 줄 오른쪽 끝 (버튼 44pt 가운데가 제목 줄 가운데에 오도록)
    titleLineWithMore: { paddingRight: sbSize.minimumTouchTarget - sbSpacing.pageHorizontal },
    moreButton: { position: 'absolute', right: 0, top: sbSpacing.rowVertical - (sbSize.minimumTouchTarget - sbTypography.rowTitle.lineHeight) / 2 },
  });
