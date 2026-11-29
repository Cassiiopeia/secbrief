import { NoticeModalDialog } from './notice-modal-dialog';
import { useNoticeModalLaunch } from './use-notice-modal-launch';

/** 앱 실행 시 공지 모달 (루트 레이아웃에 1번): 띄울 공지가 있을 때만 그림 */
export function NoticeModalLaunchEffect() {
  const { shownNotice, onClosePressed, onSnoozePressed, onCallToActionPressed } = useNoticeModalLaunch();
  if (shownNotice === undefined) return null;
  return (
    <NoticeModalDialog
      notice={shownNotice}
      onClosePressed={onClosePressed}
      onSnoozePressed={onSnoozePressed}
      onCallToActionPressed={onCallToActionPressed}
    />
  );
}
