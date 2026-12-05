import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { supportLinks } from '@/core/config/support-links';
import { AUTH_SIGN_IN_CANCELLED_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import type { AccountProvider } from '@/data/models/account';
import { sendUsageEvent } from '@/data/sources/usage-event-source';
import { SbBottomSheet, SbPressable, SbSignInButton, SbText, sbSize, sbSpacing, showSbToast, useSbTheme } from '@/design';

import { openOriginalArticle } from '../articles/open-original-article';
import { signInAndPrepareDeviceState } from './account-sign-in-service';
import { ACCOUNT_TEXTS, toFailureToastMessage, toSignInButtonLabel } from './account-texts';
import { closeLoginSheet, type LoginSheetMode, useOpenedLoginSheetMode } from './login-sheet-store';
import { discardPendingSignInAction, runPendingSignInAction } from './sign-in-gate';
import { useLastSignInProvider, useSignInOptions } from './use-sign-in-options';

// 시트 종류 > 제목
const SHEET_TITLES: Record<LoginSheetMode, string> = {
  signIn: ACCOUNT_TEXTS.signInSheetTitle,
  SAVE: ACCOUNT_TEXTS.saveGateSheetTitle,
  LIKE: ACCOUNT_TEXTS.likeGateSheetTitle,
  FOLLOW: ACCOUNT_TEXTS.followGateSheetTitle,
};
// 공급자 > 버튼 모양
const BUTTON_PROVIDERS = { KAKAO: 'kakao', APPLE: 'apple', GOOGLE: 'google' } as const;

/**
 * 로그인 시트 (루트 레이아웃에 1번, #127·#239): 제목(누른 동작) > 한 줄 > 공급자 버튼(서버 순서, 최근 로그인 배지) > 방침 링크
 * 게이트로 연 시트를 닫으면 기억한 동작을 버리고 LOGIN_PROMPT_DISMISSED
 */
export function LoginSheetHost() {
  const { colors } = useSbTheme();
  const queryClient = useQueryClient();
  const openedMode = useOpenedLoginSheetMode();
  // 닫히는 움직임 동안 글이 바뀌지 않게 마지막 종류를 남겨 둠
  const [shownMode, setShownMode] = useState<LoginSheetMode>('signIn');
  const [isSigningIn, setIsSigningIn] = useState(false);
  const { providers } = useSignInOptions();
  const lastSignInProvider = useLastSignInProvider(openedMode !== undefined);
  if (openedMode !== undefined && openedMode !== shownMode) setShownMode(openedMode);

  const onDismiss = () => {
    if (shownMode !== 'signIn') sendUsageEvent('LOGIN_PROMPT_DISMISSED');
    discardPendingSignInAction();
    closeLoginSheet();
  };

  const onProviderPressed = async (provider: AccountProvider) => {
    if (isSigningIn) return;
    setIsSigningIn(true);
    try {
      const progress = await signInAndPrepareDeviceState(provider, queryClient);
      closeLoginSheet();
      // 옮기기 질문이 있으면 답한 뒤에 이어 하기 (DeviceStateMoveSheetHost)
      if (progress !== 'completed') return;
      showSbToast(ACCOUNT_TEXTS.signedInMessage);
      await runPendingSignInAction();
    } catch (error) {
      const failure = toAppFailure(error);
      // 사용자가 공급자 창을 닫은 경우는 알리지 않음
      if (failure.errorCode !== AUTH_SIGN_IN_CANCELLED_ERROR_CODE) showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
    } finally {
      setIsSigningIn(false); // (성공·실패 공통)
    }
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
      <View style={styles.buttons}>
        {providers.map((provider) => (
          <SbSignInButton
            key={provider}
            provider={BUTTON_PROVIDERS[provider]}
            label={toSignInButtonLabel(provider)}
            badgeLabel={provider === lastSignInProvider ? ACCOUNT_TEXTS.recentSignInBadgeLabel : undefined}
            onPress={() => void onProviderPressed(provider)}
          />
        ))}
      </View>
      <View style={styles.footer}>
        <SbPressable
          accessibilityLabel={ACCOUNT_TEXTS.privacyPolicyLinkLabel}
          feedback="dim"
          onPress={() => void openOriginalArticle(supportLinks.privacyPolicyUrl)}>
          <View style={styles.footerLink}>
            <SbText variant="caption" color={colors.tertiaryLabel} isUnderlined>
              {ACCOUNT_TEXTS.privacyPolicyLinkLabel}
            </SbText>
          </View>
        </SbPressable>
      </View>
    </SbBottomSheet>
  );
}

const styles = StyleSheet.create({
  buttons: { gap: sbSpacing.medium, paddingTop: sbSpacing.medium },
  footer: { alignItems: 'center' },
  footerLink: { minHeight: sbSize.minimumTouchTarget, justifyContent: 'center', paddingHorizontal: sbSpacing.medium },
});
