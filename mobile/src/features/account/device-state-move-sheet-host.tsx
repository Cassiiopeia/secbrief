import { useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';

import { toAppFailure } from '@/core/error/app-failure';
import { SbBottomSheet, SbText, sbSize, sbSpacing, showSbToast, useSbTheme } from '@/design';

import { abandonSignIn, completeDeviceStateAnswer } from './account-sign-in-service';
import { ACCOUNT_TEXTS, toFailureToastMessage } from './account-texts';
import type { DeviceStateMoveLine } from './device-state-move';
import { type DeviceStateMoveQuestion, useOpenedDeviceStateMoveQuestion } from './device-state-move-store';
import { discardPendingSignInAction, runPendingSignInAction } from './sign-in-gate';

/**
 * 옮기기 시트 (루트 레이아웃에 1번, #239 설계 §8 (e) A안): 제목 > 옮길 값 줄(있는 것만) > 거절하면 어떻게 되는지 한 줄 > [옮기지 않기] [옮기기]
 * 답 없이 닫으면 로그인을 그만둠 (기기 값은 그대로)
 */
export function DeviceStateMoveSheetHost() {
  const { colors } = useSbTheme();
  const queryClient = useQueryClient();
  const openedQuestion = useOpenedDeviceStateMoveQuestion();
  // 닫히는 움직임 동안 글이 사라지지 않게 마지막 질문을 남겨 둠
  const [shownQuestion, setShownQuestion] = useState<DeviceStateMoveQuestion>();
  const [isAnswering, setIsAnswering] = useState(false);
  if (openedQuestion !== undefined && openedQuestion !== shownQuestion) setShownQuestion(openedQuestion);
  if (shownQuestion === undefined) return null;
  const { isFirstAccount, lines } = shownQuestion;

  const onAnswered = async (shouldMove: boolean) => {
    if (isAnswering) return;
    setIsAnswering(true);
    try {
      await completeDeviceStateAnswer(shownQuestion, shouldMove, queryClient);
      showSbToast(ACCOUNT_TEXTS.signedInMessage);
      await runPendingSignInAction();
    } catch (error) {
      // 시트를 남겨 다시 누를 수 있게
      const failure = toAppFailure(error);
      showSbToast(toFailureToastMessage(failure.userMessage, failure.errorCode));
    } finally {
      setIsAnswering(false);
    }
  };

  const onDismiss = () => {
    if (isAnswering) return;
    discardPendingSignInAction();
    void abandonSignIn();
  };

  return (
    <SbBottomSheet
      isVisible={openedQuestion !== undefined}
      title={isFirstAccount ? ACCOUNT_TEXTS.firstMoveSheetTitle : ACCOUNT_TEXTS.mergeMoveSheetTitle}
      onDismiss={onDismiss}
      dismissAccessibilityLabel={ACCOUNT_TEXTS.sheetDismissAccessibilityLabel}
      secondaryAction={{
        label: isFirstAccount ? ACCOUNT_TEXTS.firstMoveDeclineLabel : ACCOUNT_TEXTS.mergeMoveDeclineLabel,
        onPress: () => void onAnswered(false),
      }}
      primaryAction={{
        label: isFirstAccount ? ACCOUNT_TEXTS.firstMoveConfirmLabel : ACCOUNT_TEXTS.mergeMoveConfirmLabel,
        onPress: () => void onAnswered(true),
      }}>
      <View>
        {lines.map((line) => (
          <View key={line.kind} style={styles.line}>
            <SbText variant="body" color={colors.label}>
              {toLineLabel(line)}
            </SbText>
            {line.kind !== 'digest' && (
              <SbText variant="body" color={colors.secondaryLabel}>
                {ACCOUNT_TEXTS.toMoveCountLabel(line.count)}
              </SbText>
            )}
          </View>
        ))}
      </View>
      <SbText variant="caption" color={colors.tertiaryLabel}>
        {isFirstAccount ? ACCOUNT_TEXTS.firstMoveDeclineNotice : ACCOUNT_TEXTS.mergeMoveDeclineNotice}
      </SbText>
    </SbBottomSheet>
  );
}

function toLineLabel(line: DeviceStateMoveLine): string {
  if (line.kind === 'interests') return ACCOUNT_TEXTS.moveInterestsLineLabel;
  return line.kind === 'digest' ? ACCOUNT_TEXTS.moveDigestLineLabel : ACCOUNT_TEXTS.moveReadArticlesLineLabel;
}

const styles = StyleSheet.create({
  line: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', minHeight: sbSize.minimumTouchTarget, gap: sbSpacing.medium },
});
