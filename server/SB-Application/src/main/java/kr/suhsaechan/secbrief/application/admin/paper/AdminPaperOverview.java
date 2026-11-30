package kr.suhsaechan.secbrief.application.admin.paper;

/**
 * 논문 화면 숫자 카드: 전체, 요약 상태 4개, 숨김, 오늘(서울) 수집, 대기 중 요약 검토(PAPER_SUMMARY)
 */
public record AdminPaperOverview(
        long totalPaperCount,
        long pendingCount,
        long doneCount,
        long failedCount,
        long noAbstractCount,
        long hiddenCount,
        long collectedTodayCount,
        long openReviewCount
) {
}
