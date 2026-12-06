import { useState } from 'react';

import { sendUsageEvent } from '@/data/sources/usage-event-source';
import { SbBottomSheet, SbText, useSbTheme } from '@/design';

import { ACCOUNT_TEXTS } from './account-texts';
import { closeLoginSheet, type LoginSheetMode, useOpenedLoginSheetMode } from './login-sheet-store';
import { SignInButtonList } from './sign-in-button-list';
import { discardPendingSignInAction } from './sign-in-gate';

// 시트 종류 > 제목
const SHEET_TITLES: Record<LoginSheetMode, string> = {
  signIn: ACCOUNT_TEXTS.signInSheetTitle,
  SAVE: ACCOUNT_TEXTS.saveGateSheetTitle,
  LIKE: ACCOUNT_TEXTS.likeGateSheetTitle,
  FOLLOW: ACCOUNT_TEXTS.followGateSheetTitle,
  CVE: ACCOUNT_TEXTS.cveGateSheetTitle,
  CVE_SUBSCRIBE: ACCOUNT_TEXTS.cveSubscribeGateSheetTitle,
};

/**
 * 로그인 시트 (루트 레이아웃에 1번, #127·#239): 제목(누른 동작) > 한 줄 > 로그인 버튼 묶음
 * 게이트로 연 시트를 닫으면 기억한 동작을 버리고 LOGIN_PROMPT_DISMISSED
 */
export function LoginSheetHost() {
  const { colors } = useSbTheme();
  const openedMode = useOpenedLoginSheetMode();
  // 닫히는 움직임 동안 글이 바뀌지 않게 마지막 종류를 남겨 둠
  const [shownMode, setShownMode] = useState<LoginSheetMode>('signIn');
  if (openedMode !== undefined && openedMode !== shownMode) setShownMode(openedMode);

  const onDismiss = () => {
    if (shownMode !== 'signIn') sendUsageEvent('LOGIN_PROMPT_DISMISSED');
    discardPendingSignInAction();
    closeLoginSheet();
  };

  return (
    <SbBottomSheet
      isVisible={openedMode !== undefined}
      title={SHEET_TITLES[shownMode]}
      onDismiss={onDismiss}
      dismissAccessibilityLabel={ACCOUNT_TEXTS.sheetDismissAccessibilityLabel}>
      <SbText variant="body" color={colors.secondaryLabel}>
        {ACCOUNT_TEXTS.signInSheetMessage}
      </SbText>
      <SignInButtonList isVisible={openedMode !== undefined} />
    </SbBottomSheet>
  );
}
