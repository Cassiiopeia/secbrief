package kr.suhsaechan.secbrief.application.search;

import jakarta.annotation.PreDestroy;
import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.search.ArticleSearchQueryPolicy;
import kr.suhsaechan.secbrief.application.review.search.SearchMissReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewKind;
import kr.suhsaechan.secbrief.common.review.ReviewKindRepository;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 검색어 집계 저장 (#166, 1분마다): 메모리 칸 꺼냄 > search_query_daily 에 더함 > 실패 신호(0건·바로 다시 검색)는 검토 큐 SEARCH_MISS 근거
 * 일별 집계 보관 상한 = SEARCH_MISS 종류의 근거 보관 기간 (한 곳), CVE 번호 검색어는 큐에 올리지 않음 (별칭으로 못 고침)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchQueryStatsFlushService {

    private static final String ADD_DAILY_COUNT_SQL = """
            insert into search_query_daily (search_date, query_key, display_query, search_count, zero_result_count, refined_count)
            values (:searchDate, :queryKey, :displayQuery, :searchCount, :zeroResultCount, :refinedCount)
            on conflict (search_date, query_key)
            do update set search_count = search_query_daily.search_count + excluded.search_count,
                          zero_result_count = search_query_daily.zero_result_count + excluded.zero_result_count,
                          refined_count = search_query_daily.refined_count + excluded.refined_count
            """;
    private static final String DELETE_EXPIRED_DAILY_SQL = "delete from search_query_daily where search_date < :cutoffDate";
    // 근거 키: day:{서울 날짜} (그날 실패 횟수를 더함)
    private static final String DAY_EVIDENCE_KEY_PREFIX = "day:";

    private final SearchQueryStatsCounter searchQueryStatsCounter;
    private final ReviewItemRecorder reviewItemRecorder;
    private final ReviewKindRepository reviewKindRepository;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final Clock clock;

    /** 반환은 저장한 칸 수 */
    public synchronized int flush() {
        int savedKeyCount = 0;
        for (Map.Entry<SearchQueryDayKey, SearchQueryDayCount> drained : searchQueryStatsCounter.drain().entrySet()) {
            try {
                addDailyCount(drained.getKey(), drained.getValue());
                savedKeyCount++;
            } catch (RuntimeException exception) {
                searchQueryStatsCounter.restore(drained.getKey(), drained.getValue());
                log.warn("[search query] failed 500 : save postponed, cause={}", exception.getClass().getSimpleName());
                continue;
            }
            recordReviewSignal(drained.getKey(), drained.getValue());
        }
        return savedKeyCount;
    }

    /** 보관 기간 지난 일별 집계 삭제 (SEARCH_MISS 근거 보관 기간, 없으면 지우지 않음), 반환은 지운 칸 수 */
    public int deleteExpiredDailyCounts() {
        Integer retentionDays = reviewKindRepository.findByCode(SearchMissReviewKindHandler.KIND_CODE)
                .filter(ReviewKind::hasEvidenceRetention).map(ReviewKind::getEvidenceRetentionDays).orElse(null);
        if (retentionDays == null) {
            return 0;
        }
        LocalDate cutoffDate = SeoulCalendar.toSeoulDate(clock.instant()).minusDays(retentionDays);
        int deletedCount = namedParameterJdbcTemplate.update(DELETE_EXPIRED_DAILY_SQL,
                Map.of("cutoffDate", Date.valueOf(cutoffDate)));
        if (deletedCount > 0) {
            log.info("[search query] daily counts expired : rows={}", deletedCount);
        }
        return deletedCount;
    }

    private void addDailyCount(SearchQueryDayKey dayKey, SearchQueryDayCount count) {
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("searchDate", Date.valueOf(dayKey.searchDate()));
        parameters.put("queryKey", dayKey.queryKey());
        parameters.put("displayQuery", count.displayQuery());
        parameters.put("searchCount", count.searchCount());
        parameters.put("zeroResultCount", count.zeroResultCount());
        parameters.put("refinedCount", count.refinedCount());
        namedParameterJdbcTemplate.update(ADD_DAILY_COUNT_SQL, parameters);
    }

    // 실패 신호 > 검토 큐 근거 (실패해도 일별 집계는 그대로, 다시 더하지 않음)
    private void recordReviewSignal(SearchQueryDayKey dayKey, SearchQueryDayCount count) {
        if (count.failureCount() == 0 || ArticleSearchQueryPolicy.isCveIdQuery(count.displayQuery())) {
            return;
        }
        try {
            reviewItemRecorder.record(new ReviewSignal(SearchMissReviewKindHandler.KIND_CODE, dayKey.queryKey(),
                    count.displayQuery(), null, ReviewEvidence.ofCount(DAY_EVIDENCE_KEY_PREFIX + dayKey.searchDate(),
                    count.displayQuery(), (int) Math.min(count.failureCount(), Integer.MAX_VALUE))));
        } catch (RuntimeException exception) {
            log.warn("[search query] failed 500 : review signal skipped, cause={}", exception.getClass().getSimpleName());
        }
    }

    // 종료 직전 남은 수 저장 (실패해도 종료는 계속)
    @PreDestroy
    void flushOnShutdown() {
        try {
            flush();
        } catch (RuntimeException exception) {
            log.warn("[search query] failed 500 : shutdown flush, cause={}", exception.getClass().getSimpleName());
        }
    }
}
