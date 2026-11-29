package kr.suhsaechan.secbrief.application.admin.briefing;

/**
 * 요약 관련 지금 설정: 요약 틱 건수·하루 호출 상한(설정 저장소), 오늘 AI 예산 소진 여부,
 * 브리핑 없는 지난 기사 다시 요약 작업(운영 설정 summary-refetch.*, 화면에서 바꾸지 않음)
 */
public record AdminSummarySettings(int summaryBatchSize, int summaryDailyLimit, boolean isAiBudgetExhausted,
                                   boolean isRefetchJobEnabled, int refetchBatchSize, int refetchDailyArticleLimit,
                                   long refetchTickMinutes) {
}
