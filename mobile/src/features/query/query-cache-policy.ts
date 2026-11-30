import { QueryClient, focusManager } from '@tanstack/react-query';
import { AppState, Platform } from 'react-native';

import { QUERY_RETRY_DELAY_MILLISECONDS, shouldRetryQuery } from '@/core/error/app-failure';

/**
 * 조회 캐시 정책 단일 원본 (#142): 데이터 성격별 신선 유지 시간, 캐시 보관 시간, 다시 부르는 때
 * 신선한 동안은 화면을 다시 열어도 서버에 묻지 않음 (같은 키 동시 요청은 React Query 가 1번으로 합침)
 */
export const QUERY_STALE_MILLISECONDS = {
  // 자주 바뀌는 수치 5분 이내 (오늘 새 소식 건수, 최근 알림 번호): 1분
  live: 60 * 1000,
  // 소식 목록·오늘 브리핑·알림함 (수집 틱 몇 분): 2분
  feed: 2 * 60 * 1000,
  // 상세 (기사·알림·검색 결과, AI 정리가 뒤늦게 채워질 수 있음): 5분
  detail: 5 * 60 * 1000,
  // 느리게 바뀌는 참고 정보 (경보단계, 주간 동향, 키워드, 행사, 수집 출처 상태): 10분
  reference: 10 * 60 * 1000,
  // 앱이 직접 바꾸고 캐시를 갱신하는 값 (기기 저장값, 카탈로그 동기화): 다시 묻지 않음
  manual: Infinity,
} as const;

// 정책을 따로 주지 않은 조회의 신선 유지 시간 (가장 짧은 단계)
const DEFAULT_STALE_MILLISECONDS = QUERY_STALE_MILLISECONDS.live;
// 화면에서 안 쓰는 캐시를 지우기까지 (30분: 탭·뒤로 왕복 때 바로 보임, 그 뒤 무한 목록 메모리 해제)
const QUERY_GARBAGE_COLLECTION_MILLISECONDS = 30 * 60 * 1000;

/**
 * 앱 전체 조회 캐시 1개 생성: 신선 유지·보관 시간 > 재시도(1번, #87) > 앱이 앞으로 오면 오래된 조회만 다시 부름
 * 다시 부르는 때 2개: 화면이 처음 붙을 때, 앱이 앞으로 올 때 (둘 다 신선 유지 시간이 지난 조회만)
 */
export function createAppQueryClient(): QueryClient {
  connectAppForegroundToQueryFocus();
  return new QueryClient({
    defaultOptions: {
      queries: {
        staleTime: DEFAULT_STALE_MILLISECONDS,
        gcTime: QUERY_GARBAGE_COLLECTION_MILLISECONDS,
        retry: shouldRetryQuery,
        retryDelay: QUERY_RETRY_DELAY_MILLISECONDS,
        refetchOnMount: true,
        refetchOnWindowFocus: true,
      },
    },
  });
}

// 네이티브: 앱 상태 active <-> 조회 초점 (웹은 React Query 가 탭 보임 이벤트로 이미 앎)
function connectAppForegroundToQueryFocus() {
  if (Platform.OS === 'web') return;
  focusManager.setEventListener((onFocusChanged) => {
    const subscription = AppState.addEventListener('change', (appStateStatus) => onFocusChanged(appStateStatus === 'active'));
    return () => subscription.remove();
  });
}
