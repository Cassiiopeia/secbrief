/**
 * 조회 캐시 정책 (#142): 앱 전체 기본값, 단계 순서
 */
import { QUERY_STALE_MILLISECONDS, createAppQueryClient } from '@/features/query/query-cache-policy';

test('신선 유지 단계는 짧은 순: live < feed < detail < reference < manual(무한)', () => {
  const { live, feed, detail, reference, manual } = QUERY_STALE_MILLISECONDS;
  expect(live).toBeLessThan(feed);
  expect(feed).toBeLessThan(detail);
  expect(detail).toBeLessThan(reference);
  expect(manual).toBe(Infinity);
});

test('앱 캐시 기본값: 정책 없는 조회도 1분 신선, 30분 보관, 재시도 1번, 화면이 붙을 때·앱이 앞으로 올 때 오래된 것만 다시', () => {
  const queryDefaults = createAppQueryClient().getDefaultOptions().queries;
  expect(queryDefaults).toMatchObject({
    staleTime: QUERY_STALE_MILLISECONDS.live,
    gcTime: 30 * 60 * 1000,
    retryDelay: 1000,
    refetchOnMount: true,
    refetchOnWindowFocus: true,
  });
  expect(typeof queryDefaults?.retry).toBe('function');
});
