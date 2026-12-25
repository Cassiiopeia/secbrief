import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';

import { AUTH_SIGN_IN_CANCELLED_ERROR_CODE, toAppFailure } from '@/core/error/app-failure';
import {
  SbBottomActionBar,
  SbCheckRow,
  SbFilledButton,
  SbHero,
  SbListRow,
  SbRowGroup,
  SbScreen,
  SbScreenHeader,
  SbText,
  showSbToast,
  sbSpacing,
  useSbTheme,
} from '@/design';

import { goBackOrHome } from '../navigation/go-back-or-home';
import { goToProfile } from '../navigation/go-to-profile';
import { useSavedArticleEntries } from '../saved-articles/use-saved-articles';
import { SETTINGS_ROW_ICONS } from '../settings/settings-row-icons';
import { toAccountDeletionClients } from './account-deletion-clients';
import { type AccountDeletionResult, deleteSignedInAccount } from './account-deletion-flow';
import { useSignedInAccount } from './account-session';
import { ACCOUNT_TEXTS, toFailureToastMessage } from './account-texts';
import { toAppPlatform } from './app-platform';
import { useAccountSummary } from './use-account-summary';

/**
 * 계정 삭제 화면 (#241, 설계 §12): 지워지는 것(개수) + 확인 체크 > [계정 삭제하기] > 결과
 * 결과는 화면 상태로 보관 (삭제 뒤에는 로그인 정보가 없음)
 */
export function AccountDeletionScreen() {
  const [deletionResult, setDeletionResult] = useState<AccountDeletionResult>();
  if (deletionResult !== undefined) return <AccountDeletedView isAppleDisconnectGuideNeeded={deletionResult.isAppleDisconnectGuideNeeded} />;
  return <AccountDeletionConfirmView onDeleted={setDeletionResult} />;
}

/** 확인: 안내 > 지워지는 목록 > 확인 체크, 아래 고정 삭제 버튼 (체크 전에는 눌리지 않음) */
function AccountDeletionConfirmView({ onDeleted }: { onDeleted: (result: AccountDeletionResult) => void }) {
  const { colors } = useSbTheme();
  const queryClient = useQueryClient();
  const signedInAccount = useSignedInAccount();
  const counts = useAccountSummary().data?.counts;
  const { savedArticles, isLoaded } = useSavedArticleEntries();
  const [isAgreed, setIsAgreed] = useState(false);
  const [isDeleting, setIsDeleting] = useState(false);

  const onDeletePressed = async () => {
    if (signedInAccount === undefined || isDeleting) return;
    setIsDeleting(true);
    try {
      onDeleted(await deleteSignedInAccount(signedInAccount.provider, toAppPlatform(), toAccountDeletionClients(queryClient)));
    } catch (error) {
      const failure = toAppFailure(error);
      // Apple 다시 로그인 창을 닫은 경우는 알리지 않음
      if (failure.errorCode !== AUTH_SIGN_IN_CANCELLED_ERROR_CODE) showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
    } finally {
      setIsDeleting(false); // (성공·실패 공통)
    }
  };

  // 지워지는 것 4줄: 아이콘, 이름 > 개수 (받기 전에는 개수 없이)
  const deletedRows = [
    { iconName: SETTINGS_ROW_ICONS.savedArticles, title: ACCOUNT_TEXTS.deleteSavedRowTitle, count: isLoaded ? savedArticles.length : undefined },
    { iconName: SETTINGS_ROW_ICONS.likedArticles, title: ACCOUNT_TEXTS.deleteLikedRowTitle, count: counts?.liked },
    { iconName: SETTINGS_ROW_ICONS.followedStories, title: ACCOUNT_TEXTS.deleteFollowedRowTitle, count: counts?.followed },
    { iconName: SETTINGS_ROW_ICONS.otherRecords, title: ACCOUNT_TEXTS.deleteOthersRowTitle, count: undefined },
  ];
  const deleteLabel = isDeleting ? ACCOUNT_TEXTS.deletingLabel : ACCOUNT_TEXTS.deleteConfirmLabel;

  return (
    <SbScreen>
      <SbScreenHeader title={ACCOUNT_TEXTS.deleteScreenTitle} backAccessibilityLabel={ACCOUNT_TEXTS.backAccessibilityLabel} onBackPress={goBackOrHome} />
      <ScrollView contentContainerStyle={styles.content}>
        <View style={styles.heading}>
          <SbText variant="detailTitle" color={colors.label}>
            {ACCOUNT_TEXTS.deleteHeading}
          </SbText>
          <SbText variant="body" color={colors.secondaryLabel}>
            {ACCOUNT_TEXTS.deleteCaption}
          </SbText>
        </View>
        <SbRowGroup>
        {deletedRows.map((row) => {
          const countLabel = row.count === undefined ? undefined : ACCOUNT_TEXTS.toDeleteCountLabel(row.count);
          return (
            <SbListRow
              key={row.title}
              iconName={row.iconName}
              title={row.title}
              trailingLabel={countLabel}
              accessibilityLabel={countLabel === undefined ? row.title : `${row.title} ${countLabel}`}
            />
          );
        })}
        </SbRowGroup>
        <SbCheckRow label={ACCOUNT_TEXTS.deleteAgreementLabel} isChecked={isAgreed} onToggled={setIsAgreed} />
      </ScrollView>
      <SbBottomActionBar
        primaryAction={
          <SbFilledButton
            label={deleteLabel}
            tone="destructive"
            isDisabled={!isAgreed || isDeleting || signedInAccount === undefined}
            onPress={() => void onDeletePressed()}
          />
        }
      />
    </SbScreen>
  );
}

/** 결과: 가운데 그림·제목·한 줄 (Android 에서 Apple 계정이면 연결 끊기 안내), 아래 [확인] > 프로필 */
function AccountDeletedView({ isAppleDisconnectGuideNeeded }: { isAppleDisconnectGuideNeeded: boolean }) {
  return (
    <SbScreen>
      <View style={styles.result}>
        <SbHero
          iconName="check"
          title={ACCOUNT_TEXTS.deletedTitle}
          messages={
            isAppleDisconnectGuideNeeded ? [ACCOUNT_TEXTS.deletedMessage, ACCOUNT_TEXTS.deletedAppleOnAndroidNotice] : [ACCOUNT_TEXTS.deletedMessage]
          }
        />
      </View>
      <SbBottomActionBar primaryAction={<SbFilledButton label={ACCOUNT_TEXTS.deletedConfirmLabel} onPress={goToProfile} />} />
    </SbScreen>
  );
}

const styles = StyleSheet.create({
  content: { paddingBottom: sbSpacing.extraLarge },
  heading: { gap: sbSpacing.small, paddingHorizontal: sbSpacing.pageHorizontal, paddingVertical: sbSpacing.medium },
  result: { flex: 1, justifyContent: 'center' },
});
