import { useQueryClient } from '@tanstack/react-query';
import { router } from 'expo-router';
import { useState } from 'react';

import { toAppFailure } from '@/core/error/app-failure';
import { SbListRow, SbRowGroup, SbSectionHeader, showSbToast } from '@/design';

import { APP_ROUTES } from '../navigation/app-routes';
import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import { signOutKeepingDeviceCopy } from './account-sign-in-service';
import { useSignedInAccount } from './account-session';
import { ACCOUNT_TEXTS, toFailureToastMessage } from './account-texts';

/** 설정의 계정 구역 (로그인 상태만, #241): 로그아웃 > 계정 삭제(확인 화면) */
export function AccountSettingsSection() {
  const queryClient = useQueryClient();
  const signedInAccount = useSignedInAccount();
  const [isSigningOut, setIsSigningOut] = useState(false);
  if (signedInAccount === undefined) return null;

  const onSignOutPressed = async () => {
    if (isSigningOut) return;
    setIsSigningOut(true);
    try {
      await signOutKeepingDeviceCopy(queryClient);
      showSbToast(ACCOUNT_TEXTS.signedOutMessage);
    } catch (error) {
      const failure = toAppFailure(error);
      showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
    } finally {
      setIsSigningOut(false); // (성공·실패 공통)
    }
  };

  return (
    <>
      <SbSectionHeader title={ACCOUNT_TEXTS.accountSectionTitle} />
      <SbRowGroup>
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.signOut}
        title={ACCOUNT_TEXTS.signOutRowTitle}
        accessibilityLabel={ACCOUNT_TEXTS.signOutRowTitle}
        onPress={() => void onSignOutPressed()}
      />
      <SbListRow
        iconName={SETTINGS_ROW_ICONS.deleteAccount}
        title={ACCOUNT_TEXTS.deleteAccountRowTitle}
        trailingIconName="chevron-right"
        isDestructive
        accessibilityLabel={ACCOUNT_TEXTS.deleteAccountRowTitle}
        onPress={() => router.push(APP_ROUTES.accountDelete)}
      />
      </SbRowGroup>
    </>
  );
}
