package kr.suhsaechan.secbrief.application.search;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 검색어 메모리 집계 (#166, 요청 경로에서 DB 안 씀): 검색 1건 > (서울 날짜, 집계 키) 칸의 검색 수·0건 수 + 앞 검색어 칸의 바로 다시 검색 수
 * 1분마다 SearchQueryStatsFlushService 가 꺼내 저장, 기기·IP·시각은 받지 않음
 */
@Component
@RequiredArgsConstructor
public class SearchQueryStatsCounter {

    // 저장 전 칸 수 상한 (서로 다른 검색어가 1분에 이만큼 넘게 오면 새 칸은 버림, 메모리 보호)
    static final int MAXIMUM_PENDING_KEY_COUNT = 10_000;

    private final Map<SearchQueryDayKey, PendingCounts> pendingCountsByKey = new ConcurrentHashMap<>();
    private final Clock clock;

    /** 검색 1건 (searchText 는 검색 정책을 통과한 값, previousQuery 는 앱이 30초 안 이어 찾을 때만 보냄) */
    public void record(String searchText, int resultCount, String previousQuery) {
        if (SearchQueryNormalizer.hasPersonalInformation(searchText)) {
            return;
        }
        String queryKey = SearchQueryNormalizer.toQueryKey(searchText);
        if (queryKey.isEmpty()) {
            return;
        }
        LocalDate today = SeoulCalendar.toSeoulDate(clock.instant());
        PendingCounts counts = findOrCreate(new SearchQueryDayKey(today, queryKey), searchText);
        if (counts == null) {
            return;
        }
        counts.searchCount.increment();
        if (resultCount == 0) {
            counts.zeroResultCount.increment();
        }
        recordRefinement(today, queryKey, previousQuery);
    }

    /** 쌓인 수를 꺼내고 0으로 되돌림 (빈 칸은 빼고, 지난 날짜의 빈 칸은 정리) */
    public Map<SearchQueryDayKey, SearchQueryDayCount> drain() {
        Map<SearchQueryDayKey, SearchQueryDayCount> drainedCountByKey = new HashMap<>();
        pendingCountsByKey.forEach((dayKey, counts) -> {
            SearchQueryDayCount drained = new SearchQueryDayCount(counts.displayQuery, counts.searchCount.sumThenReset(),
                    counts.zeroResultCount.sumThenReset(), counts.refinedCount.sumThenReset());
            if (!drained.isEmpty()) {
                drainedCountByKey.put(dayKey, drained);
            }
        });
        LocalDate today = SeoulCalendar.toSeoulDate(clock.instant());
        pendingCountsByKey.entrySet().removeIf(entry -> entry.getKey().searchDate().isBefore(today) && entry.getValue().isEmpty());
        return drainedCountByKey;
    }

    /** 저장 실패한 수 되돌리기 (다음 주기에 다시 저장) */
    public void restore(SearchQueryDayKey dayKey, SearchQueryDayCount count) {
        PendingCounts counts = pendingCountsByKey.computeIfAbsent(dayKey, key -> new PendingCounts(count.displayQuery()));
        counts.searchCount.add(count.searchCount());
        counts.zeroResultCount.add(count.zeroResultCount());
        counts.refinedCount.add(count.refinedCount());
    }

    // 앞 검색어 칸에 바로 다시 검색 +1 (앞 검색어도 같은 거르기, 입력 중 앞부분은 세지 않음)
    private void recordRefinement(LocalDate today, String queryKey, String previousQuery) {
        if (previousQuery == null || previousQuery.isBlank() || SearchQueryNormalizer.hasPersonalInformation(previousQuery)) {
            return;
        }
        String previousQueryKey = SearchQueryNormalizer.toQueryKey(previousQuery);
        if (!SearchQueryNormalizer.isRefinement(previousQueryKey, queryKey)) {
            return;
        }
        PendingCounts previousCounts = findOrCreate(new SearchQueryDayKey(today, previousQueryKey), previousQuery);
        if (previousCounts != null) {
            previousCounts.refinedCount.increment();
        }
    }

    // 칸 찾기 > 없으면 만듦 (상한 넘으면 null)
    private PendingCounts findOrCreate(SearchQueryDayKey dayKey, String searchText) {
        PendingCounts counts = pendingCountsByKey.get(dayKey);
        if (counts != null) {
            return counts;
        }
        if (pendingCountsByKey.size() >= MAXIMUM_PENDING_KEY_COUNT) {
            return null;
        }
        return pendingCountsByKey.computeIfAbsent(dayKey,
                key -> new PendingCounts(SearchQueryNormalizer.toDisplayQuery(searchText)));
    }

    // 칸 1개의 수 3개 (보이는 표기는 처음 본 것)
    private static final class PendingCounts {
        private final String displayQuery;
        private final LongAdder searchCount = new LongAdder();
        private final LongAdder zeroResultCount = new LongAdder();
        private final LongAdder refinedCount = new LongAdder();

        private PendingCounts(String displayQuery) {
            this.displayQuery = displayQuery;
        }

        private boolean isEmpty() {
            return searchCount.sum() == 0 && zeroResultCount.sum() == 0 && refinedCount.sum() == 0;
        }
    }
}
