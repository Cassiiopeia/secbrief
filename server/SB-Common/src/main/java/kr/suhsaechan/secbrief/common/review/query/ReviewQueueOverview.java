package kr.suhsaechan.secbrief.common.review.query;

import java.util.List;

/**
 * 검토할 일 전체: 켜진 종류 현황 + 대기·추천 합계 (대시보드 신호)
 */
public record ReviewQueueOverview(List<ReviewKindSummary> kindSummaries, long pendingCount, long recommendedCount) {

    public boolean hasPending() {
        return pendingCount > 0;
    }
}
