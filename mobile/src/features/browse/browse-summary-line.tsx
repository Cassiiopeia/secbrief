import { StyleSheet, View } from 'react-native';

import { SbPressable, SbText, sbSpacing, useSbTheme } from '@/design';

import type { BrowseSummaryView } from './browse-list-view';

const MARK_ALL_READ_LABEL = '모두 읽음';

/** 모아 보기 요약 줄 (#128): 이번 주 N건 · 새 N건 + 오른쪽 모두 읽음 (안 읽은 것이 있을 때만) */
export function BrowseSummaryLine({ summary, onMarkAllReadPressed }: { summary: BrowseSummaryView; onMarkAllReadPressed: () => void }) {
  const { colors } = useSbTheme();
  return (
    <View style={styles.line}>
      <View style={styles.counts} accessible accessibilityLabel={[summary.weekCountLabel, summary.newCountLabel].filter(Boolean).join(', ')}>
        <SbText variant="timeLabel" color={colors.tertiaryLabel}>
          {summary.weekCountLabel}
        </SbText>
        {summary.newCountLabel !== undefined && (
          <SbText variant="timeLabel" color={colors.urgent}>
            {summary.newCountLabel}
          </SbText>
        )}
      </View>
      {summary.unreadArticleIds.length > 0 && (
        <SbPressable accessibilityLabel={MARK_ALL_READ_LABEL} onPress={onMarkAllReadPressed} feedback="dim">
          <View style={styles.markAllRead}>
            <SbText variant="caption" color={colors.secondaryLabel}>
              {MARK_ALL_READ_LABEL}
            </SbText>
          </View>
        </SbPressable>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  line: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingLeft: sbSpacing.pageHorizontal,
    paddingRight: sbSpacing.small,
  },
  counts: { flexDirection: 'row', alignItems: 'center', gap: sbSpacing.small },
  markAllRead: { paddingHorizontal: sbSpacing.small, paddingVertical: sbSpacing.compact },
});
