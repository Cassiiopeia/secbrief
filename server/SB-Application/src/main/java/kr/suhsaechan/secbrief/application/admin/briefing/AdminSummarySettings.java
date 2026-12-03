package kr.suhsaechan.secbrief.application.admin.briefing;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryDailyUsage;
import kr.suhsaechan.secbrief.application.ai.AiMonthlyBudgetStatus;

/**
 * 요약 관련 지금 설정: 요약 틱 건수·하루 호출 상한(설정 저장소), AI 예산 소진 여부,
 * 브리핑 없는 지난 기사 다시 요약 작업(운영 설정 summary-refetch.*, 화면에서 바꾸지 않음),
 * 오늘 요약 사용량(마지막 틱 기준)·이번 달 AI 예산 상태 (#252)
 */
public record AdminSummarySettings(int summaryBatchSize, int summaryDailyLimit, boolean isAiBudgetExhausted,
                                   boolean isRefetchJobEnabled, int refetchBatchSize, int refetchDailyArticleLimit,
                                   long refetchTickMinutes, ArticleSummaryDailyUsage dailyUsage,
                                   AiMonthlyBudgetStatus monthlyBudget) {

    // 화면 시각 표기: 서울 시:분
    private static final DateTimeFormatter SEOUL_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("HH:mm").withZone(SeoulCalendar.SEOUL);

    /** 오늘 하루 상한에 닿은 시각 (서울 HH:mm, 닿지 않았으면 null) */
    public String dailyLimitReachedTimeLabel() {
        return toSeoulTimeLabel(dailyUsage.dailyLimitReachedAt());
    }

    /** 오늘 긴급 소식 몫만 남은 시각 (서울 HH:mm, 아니면 null) */
    public String routineHoldStartedTimeLabel() {
        return toSeoulTimeLabel(dailyUsage.routineHoldStartedAt());
    }

    private static String toSeoulTimeLabel(Instant instant) {
        return instant == null ? null : SEOUL_TIME_FORMATTER.format(instant);
    }
}
