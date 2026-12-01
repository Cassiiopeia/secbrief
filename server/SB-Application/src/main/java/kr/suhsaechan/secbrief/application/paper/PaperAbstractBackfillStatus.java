package kr.suhsaechan.secbrief.application.paper;

/**
 * 초록 다시 받기 지금 상태 한 줄 (#225): 틱 판정과 관리자 논문 화면이 같은 값을 씀
 * @param todayFetchCount 오늘(서울) 초록 받기를 시도한 논문 수 (DB 시도 시각 기준, 재시작해도 유지)
 * @param remainingTargetCount 지금 다시 받을 수 있는 논문 수 (못 찾은 논문은 30일 뒤에 다시 셈)
 */
public record PaperAbstractBackfillStatus(
        PaperAbstractBackfillState state,
        long todayFetchCount,
        int dailyLimit,
        long pendingSummaryCount,
        int pendingCeiling,
        long remainingTargetCount
) {

    /** 오늘 더 받을 수 있는 논문 수 (0 이상) */
    public long remainingDailyFetchCount() {
        return Math.max(0, dailyLimit - todayFetchCount);
    }

    /** 요약 대기 상한까지 더 채울 수 있는 논문 수 (0 이상) */
    public long remainingPendingRoom() {
        return Math.max(0, pendingCeiling - pendingSummaryCount);
    }
}
