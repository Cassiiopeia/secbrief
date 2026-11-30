import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';

import { type AppFailure, toAppFailure } from '@/core/error/app-failure';
import { DEFAULT_PAPER_DIGEST_SETTINGS, type PaperDigestSettings } from '@/data/models/paper-digest-settings';
import { readStoredPaperDigestSettings } from '@/data/sources/paper-digest-storage';
import { showSbToast } from '@/design';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';
import { toPaperTopicNameByCode } from './paper-card-view';
import { savePaperDigest } from './paper-digest-service';
import { toPaperDigestFailedMessage, toPaperDigestSavedMessage } from './paper-digest-view-state';
import { usePaperTopics } from './use-paper-queries';

// React Query 캐시 키: 기기에 저장된 논문 묶음 알림 설정 (더보기 구역·논문 탭 알약 공통)
export const PAPER_DIGEST_SETTINGS_QUERY_KEY = ['paper-digest-settings'] as const;

/**
 * 논문 묶음 알림 상태·저장 (#193): 기기 저장값 > 바꾼 값을 먼저 보여 줌 > 서버 저장 > 실패면 이전 값 + 에러 코드 알림 막대
 * 저장 중에 다시 바꾸면 무시 (요청 순서가 뒤바뀌면 서버와 기기 값이 어긋남)
 * 실패 표시 2가지: 논문 탭 알약은 알림 막대(shouldToastFailure), 더보기 구역은 구역 안 오류 줄(saveFailure·다시 시도)
 */
export function usePaperDigestSettings({ shouldToastFailure }: { shouldToastFailure: boolean }) {
  const queryClient = useQueryClient();
  const topics = usePaperTopics().data ?? [];
  const topicNameByCode = toPaperTopicNameByCode(topics);
  const storedQuery = useQuery({
    queryKey: PAPER_DIGEST_SETTINGS_QUERY_KEY,
    queryFn: readStoredPaperDigestSettings,
    staleTime: QUERY_STALE_MILLISECONDS.manual,
  });
  const saveMutation = useMutation({
    mutationFn: savePaperDigest,
    onMutate: async (nextSettings) => {
      await queryClient.cancelQueries({ queryKey: PAPER_DIGEST_SETTINGS_QUERY_KEY });
      const previousSettings =
        queryClient.getQueryData<PaperDigestSettings>(PAPER_DIGEST_SETTINGS_QUERY_KEY) ?? DEFAULT_PAPER_DIGEST_SETTINGS;
      queryClient.setQueryData(PAPER_DIGEST_SETTINGS_QUERY_KEY, nextSettings);
      return { previousSettings };
    },
    onError: (error, _nextSettings, context) => {
      if (context !== undefined) queryClient.setQueryData(PAPER_DIGEST_SETTINGS_QUERY_KEY, context.previousSettings);
      if (shouldToastFailure) showSbToast(toPaperDigestFailedMessage(toAppFailure(error).errorCode));
    },
    onSuccess: (result, _nextSettings, context) => {
      // 서버가 돌려준 값이 원본 (모르는·숨긴 분야는 빠짐)
      queryClient.setQueryData(PAPER_DIGEST_SETTINGS_QUERY_KEY, result.settings);
      showSbToast(toPaperDigestSavedMessage(context.previousSettings, result));
    },
  });

  const settings = storedQuery.data ?? DEFAULT_PAPER_DIGEST_SETTINGS;
  const saveFailure: AppFailure | undefined = saveMutation.isError ? toAppFailure(saveMutation.error) : undefined;

  return {
    settings,
    topics,
    topicNameByCode,
    isSaving: saveMutation.isPending,
    saveFailure,
    save: (nextSettings: PaperDigestSettings) => {
      if (saveMutation.isPending) return;
      saveMutation.mutate(nextSettings);
    },
    retrySave: () => {
      if (saveMutation.variables !== undefined) saveMutation.mutate(saveMutation.variables);
    },
  };
}
