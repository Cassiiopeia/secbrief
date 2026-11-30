package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.search.SearchQueryStatsFlushService;
import kr.suhsaechan.secbrief.common.review.ReviewEvidenceRetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 검토 근거 보관 정리 틱 (#168): 종류별 근거 보관 기간 지난 근거 > 검색어 일별 집계 (같은 기간, #166)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.review.retention-enabled", havingValue = "true", matchIfMissing = true)
public class ReviewEvidenceRetentionScheduler {

    private final ReviewEvidenceRetentionService reviewEvidenceRetentionService;
    private final SearchQueryStatsFlushService searchQueryStatsFlushService;

    @Scheduled(fixedDelayString = "${secbrief.review.retention-tick-milliseconds}",
            initialDelayString = "${secbrief.review.retention-initial-delay-milliseconds}")
    public void deleteExpiredEvidence() {
        reviewEvidenceRetentionService.deleteExpiredEvidence();
        searchQueryStatsFlushService.deleteExpiredDailyCounts();
    }
}
