import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { supportLinks } from '@/core/config/support-links';
import { AUTH_SIGN_IN_CANCELLED_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import type { AccountProvider } from '@/data/models/account';
import { sendUsageEvent } from '@/data/sources/usage-event-source';
import { SbBottomSheet, SbPressable, SbSignInButton, SbText, sbSize, sbSpacing, showSbToast, useSbTheme } from '@/design';

import { openOriginalArticle } from '../articles/open-original-article';
import { signInAndMergeDeviceState } from './account-sign-in-service';
import { ACCOUNT_TEXTS, toFailureToastMessage, toSignInButtonLabel } from './account-texts';
import { closeLoginSheet, type LoginSheetMode, useOpenedLoginSheetMode } from './login-sheet-store';
import { useSignInProviders } from './use-sign-in-providers';

/**
 * 로그인 시트 (루트 레이아웃에 1번, #127 §8 (c) A안): 제목 > 한 줄 > 공급자 버튼(서버 순서) > 방침 링크 또는 나중에 할게요
 * signIn 더보기 로그인 버튼, prompt 저장 N건째·관심 기술 저장 직후 안내 (닫으면 LOGIN_PROMPT_DISMISSED)
 */
export function LoginSheetHost() {
  const { colors } = useSbTheme();
  const queryClient = useQueryClient();
  const openedMode = useOpenedLoginSheetMode();
  // 닫히는 움직임 동안 글이 바뀌지 않게 마지막 종류를 남겨 둠
  const [shownMode, setShownMode] = useState<LoginSheetMode>('signIn');
  const [isSigningIn, setIsSigningIn] = useState(false);
  const providers = useSignInProviders(openedMode !== undefined);
  if (openedMode !== undefined && openedMode !== shownMode) setShownMode(openedMode);
  const isPrompt = shownMode === 'prompt';

  const onDismiss = () => {
    if (isPrompt) sendUsageEvent('LOGIN_PROMPT_DISMISSED');
    closeLoginSheet();
  };

  const onProviderPressed = async (provider: AccountProvider) => {
    if (isSigningIn) return;
    setIsSigningIn(true);
    try {
      await signInAndMergeDeviceState(provider, queryClient);
      closeLoginSheet();
      showSbToast(ACCOUNT_TEXTS.signedInMessage);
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
      title={isPrompt ? ACCOUNT_TEXTS.promptSheetTitle : ACCOUNT_TEXTS.signInSheetTitle}
      onDismiss={onDismiss}
      dismissAccessibilityLabel={ACCOUNT_TEXTS.sheetDismissAccessibilityLabel}>
      <SbText variant="body" color={colors.secondaryLabel}>
        {isPrompt ? ACCOUNT_TEXTS.promptSheetMessage : ACCOUNT_TEXTS.signInSheetMessage}
      </SbText>
      <View style={styles.buttons}>
        {providers.map((provider) => (
          <SbSignInButton
            key={provider}
            provider={provider === 'APPLE' ? 'apple' : 'google'}
            label={toSignInButtonLabel(provider)}
            onPress={() => void onProviderPressed(provider)}
          />
        ))}
      </View>
      <View style={styles.footer}>
        <SbPressable
          accessibilityLabel={isPrompt ? ACCOUNT_TEXTS.promptLaterLabel : ACCOUNT_TEXTS.privacyPolicyLinkLabel}
          feedback="dim"
          onPress={isPrompt ? onDismiss : () => void openOriginalArticle(supportLinks.privacyPolicyUrl)}>
          <View style={styles.footerLink}>
            {isPrompt ? (
              <SbText variant="button" color={colors.label}>
                {ACCOUNT_TEXTS.promptLaterLabel}
              </SbText>
            ) : (
              <SbText variant="caption" color={colors.tertiaryLabel} isUnderlined>
                {ACCOUNT_TEXTS.privacyPolicyLinkLabel}
              </SbText>
            )}
          </View>
        </SbPressable>
      </View>
    </SbBottomSheet>
  );
}

const styles = StyleSheet.create({
  buttons: { gap: sbSpacing.small, paddingTop: sbSpacing.small },
  footer: { alignItems: 'center' },
  footerLink: { minHeight: sbSize.minimumTouchTarget, justifyContent: 'center', paddingHorizontal: sbSpacing.medium },
});
