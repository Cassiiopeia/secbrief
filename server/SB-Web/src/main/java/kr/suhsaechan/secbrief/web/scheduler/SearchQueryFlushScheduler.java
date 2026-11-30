package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.search.SearchQueryStatsFlushService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 검색어 집계 저장 틱 (#166): 메모리 칸 > search_query_daily + 검색 실패 검토 큐
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.search-query.flush-enabled", havingValue = "true", matchIfMissing = true)
public class SearchQueryFlushScheduler {

    private final SearchQueryStatsFlushService searchQueryStatsFlushService;

    @Scheduled(fixedDelayString = "${secbrief.search-query.flush-tick-milliseconds}",
            initialDelayString = "${secbrief.search-query.flush-tick-milliseconds}")
    public void flushSearchQueries() {
        searchQueryStatsFlushService.flush();
    }
}
