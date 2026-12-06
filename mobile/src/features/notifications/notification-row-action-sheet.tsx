import { useQueryClient } from '@tanstack/react-query';

import { toAppFailure } from '@/core/error/app-failure';
import { SbBottomSheet, SbSheetActionRow, SbText, useSbTheme } from '@/design';

import { muteNotificationInterest } from './notification-interest-mute';
import type { NotificationInboxRowView } from './notification-inbox-view';
import { NOTIFICATION_ROW_ACTION_TEXTS, toMuteInterestLabel } from './notification-row-action-texts';
import { useNotificationInterestLinks } from './use-notification-interest-links';

interface NotificationRowActionSheetProps {
  rowView: NotificationInboxRowView;
  isVisible: boolean;
  onDismiss: () => void;
  onReducePressed: () => void;
  onMarkReadPressed: () => void;
}

/**
 * 알림함 행 더보기 시트 (#308): 이 알림을 보내게 한 관심 기술 끄기(있을 때만) > 이런 알림 줄이기 > 읽음 표시(새 알림만)
 * 끄기 줄은 위에 둠 (늦게 도착해도 아래 줄 자리가 움직이지 않게)
 */
export function NotificationRowActionSheet({ rowView, isVisible, onDismiss, onReducePressed, onMarkReadPressed }: NotificationRowActionSheetProps) {
  const { colors } = useSbTheme();
  const queryClient = useQueryClient();
  const linksQuery = useNotificationInterestLinks(rowView.id);
  const links = linksQuery.data ?? [];
  return (
    <SbBottomSheet
      isVisible={isVisible}
      title={rowView.title}
      onDismiss={onDismiss}
      secondaryAction={{ label: NOTIFICATION_ROW_ACTION_TEXTS.closeLabel, onPress: onDismiss }}
      dismissAccessibilityLabel={NOTIFICATION_ROW_ACTION_TEXTS.closeLabel}>
      {linksQuery.isError && (
        <SbText variant="caption" color={colors.tertiaryLabel}>
          {NOTIFICATION_ROW_ACTION_TEXTS.linksLoadFailed(toAppFailure(linksQuery.error).errorCode)}
        </SbText>
      )}
      <>
        {links.map((link) => (
          <SbSheetActionRow
            key={`${link.kind}:${link.code}`}
            iconName="notifications-off"
            title={toMuteInterestLabel(link.kind)}
            detail={link.name}
            onPress={() => {
              onDismiss();
              void muteNotificationInterest(queryClient, link);
            }}
          />
        ))}
        <SbSheetActionRow
          iconName="filter-list"
          title={NOTIFICATION_ROW_ACTION_TEXTS.reduceLabel}
          isLast={!rowView.isNew}
          onPress={onReducePressed}
        />
        {rowView.isNew && (
          <SbSheetActionRow iconName="done-all" title={NOTIFICATION_ROW_ACTION_TEXTS.markReadLabel} isLast onPress={onMarkReadPressed} />
        )}
      </>
    </SbBottomSheet>
  );
}
