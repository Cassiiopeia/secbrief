import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';

import { toAppFailure } from '@/core/error/app-failure';
import type { NotificationFeedbackKind, NotificationFeedbackResult } from '@/data/models/notification-feedback';
import { fetchNotificationFeedbackReasons, sendNotificationFeedback } from '@/data/sources/notification-feedback-source';
import { showSbToast } from '@/design';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { NOTIFICATION_FEEDBACK_TEXTS, toFeedbackFailedMessage } from './notification-feedback-texts';
import { findPushTokenWithoutAsking } from './push-registration-service';
import { syncSubscribedInterestLinks } from './sync-subscribed-interest-links';

// React Query 캐시 키: 관련 없어요 사유 (서버 데이터, 앱이 켜져 있는 동안)
const FEEDBACK_REASONS_QUERY_KEY = ['notification-feedback-reasons'] as const;

/** 시트 단계: 닫힘 > 사유 고르기 > 결과 (보내게 한 관심 기술) */
export type NotificationFeedbackSheetStep =
  { name: 'closed' } | { name: 'reasons' } | { name: 'result'; result: NotificationFeedbackResult };

/**
 * 알림 1건 피드백 (#165): 도움됐어요는 바로 보내고 알림 막대, 관련 없어요는 시트에서 사유 1번 누름 > 보내기 > 결과 단계
 * 기기 토큰은 권한이 있을 때만 붙임 (묻지 않음), 실패는 에러 코드 알림 막대 + 고른 표시를 되돌림
 */
export function useNotificationFeedback(notificationId: number, isReasonSheetOpenedOnStart = false) {
  const [sheetStep, setSheetStep] = useState<NotificationFeedbackSheetStep>(
    isReasonSheetOpenedOnStart ? { name: 'reasons' } : { name: 'closed' },
  );
  const [sentKind, setSentKind] = useState<NotificationFeedbackKind | undefined>(undefined);
  const reasonsQuery = useQuery({
    queryKey: FEEDBACK_REASONS_QUERY_KEY,
    queryFn: fetchNotificationFeedbackReasons,
    staleTime: QUERY_STALE_MILLISECONDS.manual,
    enabled: sheetStep.name === 'reasons',
  });

  const queryClient = useQueryClient();
  const sendMutation = useMutation({
    mutationFn: async ({ kind, reasonCode }: { kind: NotificationFeedbackKind; reasonCode?: string }) => {
      const feedbackResult = await sendNotificationFeedback(notificationId, {
        kind,
        reasonCode,
        pushToken: await findPushTokenWithoutAsking(),
      });
      await syncSubscribedInterestLinks(queryClient, feedbackResult.interestLinks); // (결과 시트 알약 = 관심 기술 캐시)
      return feedbackResult;
    },
    onMutate: ({ kind }) => {
      const previousKind = sentKind;
      setSentKind(kind);
      return { previousKind };
    },
    onError: (error, _variables, context) => {
      setSentKind(context?.previousKind);
      setSheetStep({ name: 'closed' });
      showSbToast(toFeedbackFailedMessage(toAppFailure(error).errorCode));
    },
    onSuccess: (result) => {
      if (result.kind === 'HELPFUL') {
        showSbToast(NOTIFICATION_FEEDBACK_TEXTS.helpfulSavedMessage);
        return;
      }
      setSheetStep({ name: 'result', result });
    },
  });

  return {
    sentKind,
    sheetStep,
    reasonsQuery,
    isSending: sendMutation.isPending,
    sendHelpful: () => {
      if (!sendMutation.isPending) sendMutation.mutate({ kind: 'HELPFUL' });
    },
    openReasons: () => setSheetStep({ name: 'reasons' }),
    /** 사유 1번 누름 = 보내기 (보내는 중에 다시 누르면 무시) */
    sendNotRelevant: (reasonCode: string) => {
      if (!sendMutation.isPending) sendMutation.mutate({ kind: 'NOT_RELEVANT', reasonCode });
    },
    closeSheet: () => setSheetStep({ name: 'closed' }),
  };
}
