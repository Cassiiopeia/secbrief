import { useInfiniteQuery, useQuery } from '@tanstack/react-query';

import { fetchPaperDetail, fetchPaperDigestNotification, fetchPaperPage, fetchPaperTopics, fetchPaperTrend } from '@/data/sources/paper-source';

import { QUERY_STALE_MILLISECONDS } from '../query/query-cache-policy';

// React Query 캐시 키 머리: 논문 (분야·목록·상세·트렌드·묶음)
const PAPER_QUERY_KEY_ROOT = 'papers';

/** 보이는 연구 분야 (관리자가 가끔 바꾸는 참고 정보) */
export function usePaperTopics() {
  return useQuery({ queryKey: [PAPER_QUERY_KEY_ROOT, 'topics'], queryFn: fetchPaperTopics, staleTime: QUERY_STALE_MILLISECONDS.reference });
}

/** 논문 무한 목록 (분야별 캐시, 다음 페이지는 서버 커서) */
export function usePaperPages(topicCode: string | undefined) {
  return useInfiniteQuery({
    queryKey: [PAPER_QUERY_KEY_ROOT, 'list', topicCode ?? 'all'],
    queryFn: ({ pageParam }) => fetchPaperPage(topicCode, pageParam),
    initialPageParam: undefined as string | undefined,
    getNextPageParam: (lastPage) => lastPage.nextCursor,
    staleTime: QUERY_STALE_MILLISECONDS.feed,
  });
}

/** 논문 상세 (요약이 뒤늦게 채워질 수 있음) */
export function usePaperDetail(paperId: string) {
  return useQuery({
    queryKey: [PAPER_QUERY_KEY_ROOT, 'detail', paperId],
    queryFn: () => fetchPaperDetail(paperId),
    enabled: paperId !== '',
    staleTime: QUERY_STALE_MILLISECONDS.detail,
  });
}

/** 주간 트렌드 (주를 주지 않으면 가장 최근 주, 주 1회 바뀜) */
export function usePaperTrend(weekStartDate?: string) {
  return useQuery({
    queryKey: [PAPER_QUERY_KEY_ROOT, 'trend', weekStartDate ?? 'latest'],
    queryFn: () => fetchPaperTrend(weekStartDate),
    staleTime: QUERY_STALE_MILLISECONDS.reference,
  });
}

/** 논문 묶음 알림 상세 (보낸 뒤 바뀌지 않음) */
export function usePaperDigestNotification(notificationId: string) {
  return useQuery({
    queryKey: [PAPER_QUERY_KEY_ROOT, 'digest', notificationId],
    queryFn: () => fetchPaperDigestNotification(notificationId),
    enabled: notificationId !== '',
    staleTime: QUERY_STALE_MILLISECONDS.detail,
  });
}
