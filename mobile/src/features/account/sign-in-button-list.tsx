import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { supportLinks } from '@/core/config/support-links';
import { AUTH_SIGN_IN_CANCELLED_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import type { AccountProvider } from '@/data/models/account';
import { SbPressable, SbSignInButton, SbText, sbSize, sbSpacing, showSbToast, useSbTheme } from '@/design';

import { openOriginalArticle } from '../articles/open-original-article';
import { signInAndPrepareDeviceState } from './account-sign-in-service';
import { ACCOUNT_TEXTS, toFailureToastMessage, toSignInButtonLabel } from './account-texts';
import { closeLoginSheet } from './login-sheet-store';
import { runPendingSignInAction } from './sign-in-gate';
import { useLastSignInProvider, useSignInOptions } from './use-sign-in-options';

// 공급자 > 버튼 모양
const BUTTON_PROVIDERS = { KAKAO: 'kakao', APPLE: 'apple', GOOGLE: 'google' } as const;

/**
 * 로그인 버튼 묶음 (로그인 시트·프로필 안내 카드 공통): 공급자 버튼(서버 순서, 최근 로그인 배지) > 방침 링크
 * 로그인 성공 > 시트 닫기 > 옮기기 질문이 없으면 알림 + 기억한 동작 이어 하기
 */
export function SignInButtonList({ isVisible = true }: { isVisible?: boolean }) {
  const { colors } = useSbTheme();
  const queryClient = useQueryClient();
  const [isSigningIn, setIsSigningIn] = useState(false);
  const { providers } = useSignInOptions();
  const lastSignInProvider = useLastSignInProvider(isVisible);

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
    <>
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
    </>
  );
}

const styles = StyleSheet.create({
  buttons: { gap: sbSpacing.medium, paddingTop: sbSpacing.medium },
  footer: { alignItems: 'center' },
  footerLink: { minHeight: sbSize.minimumTouchTarget, justifyContent: 'center', paddingHorizontal: sbSpacing.medium },
});
