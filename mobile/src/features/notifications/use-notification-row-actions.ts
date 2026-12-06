import { useEffect, useState } from 'react';

import { sbMotion } from '@/design';

import type { NotificationInboxRowView } from './notification-inbox-view';
import { useNotificationReadStateUpdaters } from './use-notification-read-state';

// 앞 시트(Modal)가 내려가 떨어진 뒤 다음 시트를 올리는 여유 (iOS 는 겹쳐 띄우지 못함)
const NEXT_SHEET_DELAY_MILLISECONDS = sbMotion.sheetHideMilliseconds + 150;

/** 더보기 시트 1개와 사유 시트의 대상 (목록이 가짐, 누를 때마다 새로 열리게 순번) */
interface SheetTarget {
  rowView: NotificationInboxRowView;
  requestNumber: number;
  isOpen: boolean;
}

/** 알림함 행 동작 (#308): 더보기 시트 열고 닫기 > 줄이기(앞 시트가 닫힌 뒤 사유 시트) · 읽음 표시 */
export function useNotificationRowActions() {
  const [sheetTarget, setSheetTarget] = useState<SheetTarget>();
  const [reduceTarget, setReduceTarget] = useState<{ notificationId: number; requestNumber: number }>();
  const [pendingReduceTarget, setPendingReduceTarget] = useState<{ notificationId: number; requestNumber: number }>();
  const { markNotificationOpened } = useNotificationReadStateUpdaters();

  useEffect(() => {
    if (pendingReduceTarget === undefined) return;
    const openTimer = setTimeout(() => {
      setSheetTarget(undefined);
      setReduceTarget(pendingReduceTarget);
    }, NEXT_SHEET_DELAY_MILLISECONDS);
    return () => clearTimeout(openTimer);
  }, [pendingReduceTarget]);

  const closeSheet = () => setSheetTarget((current) => current && { ...current, isOpen: false });
  return {
    sheetTarget,
    reduceTarget,
    closeSheet,
    openSheet: (rowView: NotificationInboxRowView) =>
      setSheetTarget((current) => ({ rowView, requestNumber: (current?.requestNumber ?? 0) + 1, isOpen: true })),
    reduceAlerts: () => {
      if (sheetTarget === undefined) return;
      closeSheet();
      setPendingReduceTarget((current) => ({ notificationId: sheetTarget.rowView.id, requestNumber: (current?.requestNumber ?? 0) + 1 }));
    },
    markRead: () => {
      if (sheetTarget === undefined) return;
      markNotificationOpened(sheetTarget.rowView.id);
      closeSheet();
    },
  };
}
