import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { toAppFailure } from '@/core/error/app-failure';
import { type AlertInterests, type InterestTag, hasAlertInterest, toInterestsWithTag } from '@/data/models/alert-interest';
import { showSbToast } from '@/design';

import { useTagCatalogIndex } from '../catalog/use-tag-catalog';
import { saveSingleAlertInterest } from '../notifications/push-registration-service';
import { toInterestTagName, toSubscriptionFailedMessage, toSubscriptionSavedMessage } from './interest-subscription-texts';
import { ALERT_INTERESTS_QUERY_KEY, useAlertInterests } from './use-alert-interests';
import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

// React Query 캐시 키: 권한 없이 켠 관심 기술이 있어 기기 설정 안내를 보일지 (앱이 켜져 있는 동안만)
const PERMISSION_NOTICE_QUERY_KEY = ['interest-permission-notice'] as const;

/**
 * 관심 기술 1개 알림 받기 상태·켜기·끄기 (#128 알약·시트·안내 카드 공통, 상태는 관심 기술 캐시 한 곳)
 * 누름 > 바로 바꿔 보임 > 서버 저장 > 실패면 이전 값 + 에러 코드 알림 막대. 카탈로그에 없는 code 는 isAvailable false
 */
export function useInterestSubscription(tag: InterestTag | undefined) {
  const queryClient = useQueryClient();
  const catalogTag = useTagCatalogIndex().findTag(tag?.kind ?? 'PRODUCT', tag?.code);
  const interests = useAlertInterests();
  const isSubscribed = tag !== undefined && hasAlertInterest(interests, tag);
  const tagName = catalogTag === undefined ? '' : toInterestTagName(catalogTag);

  const toggleMutation = useMutation({
    mutationFn: ({ targetTag, isNextSubscribed }: { targetTag: InterestTag; isNextSubscribed: boolean }) =>
      saveSingleAlertInterest(targetTag, isNextSubscribed),
    onMutate: async ({ targetTag, isNextSubscribed }) => {
      await queryClient.cancelQueries({ queryKey: ALERT_INTERESTS_QUERY_KEY });
      const previousInterests = queryClient.getQueryData<AlertInterests>(ALERT_INTERESTS_QUERY_KEY) ?? interests;
      queryClient.setQueryData(ALERT_INTERESTS_QUERY_KEY, toInterestsWithTag(previousInterests, targetTag, isNextSubscribed));
      return { previousInterests };
    },
    onError: (error, { isNextSubscribed }, context) => {
      if (context !== undefined) queryClient.setQueryData(ALERT_INTERESTS_QUERY_KEY, context.previousInterests);
      showSbToast(toSubscriptionFailedMessage(isNextSubscribed, toAppFailure(error).errorCode));
    },
    onSuccess: (result, { isNextSubscribed }) => {
      // 서버가 돌려준 값이 원본 (지워진 code 는 빠짐)
      queryClient.setQueryData(ALERT_INTERESTS_QUERY_KEY, result.interests);
      if (result.outcome === 'permissionDenied') queryClient.setQueryData(PERMISSION_NOTICE_QUERY_KEY, true);
      showSbToast(toSubscriptionSavedMessage(tagName, isNextSubscribed, result.outcome));
    },
  });

  return {
    isAvailable: catalogTag !== undefined,
    tagName,
    isSubscribed,
    /** 켜기·끄기 (저장 중에 다시 누르면 무시: 요청 순서가 뒤바뀌지 않게) */
    toggle: () => {
      if (tag === undefined || catalogTag === undefined || toggleMutation.isPending) return;
      toggleMutation.mutate({ targetTag: tag, isNextSubscribed: !isSubscribed });
    },
  };
}

/** 권한 없이 켠 뒤 기기 설정 안내 (e-2): 보일지 + 닫기 (설정 열기를 누르면 닫음) */
export function useInterestPermissionNotice() {
  const queryClient = useQueryClient();
  const noticeQuery = useQuery({ queryKey: PERMISSION_NOTICE_QUERY_KEY, queryFn: () => false, staleTime: QUERY_STALE_MILLISECONDS.manual });
  return {
    isVisible: noticeQuery.data === true,
    dismiss: () => queryClient.setQueryData(PERMISSION_NOTICE_QUERY_KEY, false),
  };
}
