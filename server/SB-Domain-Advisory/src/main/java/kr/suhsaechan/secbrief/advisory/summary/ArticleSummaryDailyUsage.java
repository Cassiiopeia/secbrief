package kr.suhsaechan.secbrief.advisory.summary;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

/**
 * 기사 요약 오늘 사용량 (마지막 틱 기준, #252): 서울 날짜, 쓴 호출 수, 하루 상한, 먼저 할 기사 몫, 상한·몫에 닿은 시각, AI 예산 소진
 * 호출 수는 서버 메모리에서 셈 (다시 띄우면 0부터), 먼저 할 기사 몫 = 평소 기사가 쓰지 않고 남겨 두는 호출 수
 */
public record ArticleSummaryDailyUsage(LocalDate seoulDate, int usedCallCount, int dailyLimit,
                                       int highPriorityReserveCallCount, Instant routineHoldStartedAt,
                                       Instant dailyLimitReachedAt, boolean isAiBudgetExhausted) {

    /** 틱이 아직 돌지 않은 상태 (서버를 띄운 직후) */
    public static ArticleSummaryDailyUsage notStarted() {
        return new ArticleSummaryDailyUsage(null, 0, 0, 0, null, null, false);
    }

    /** 평소 기사가 쓸 수 있는 호출 수 (하루 상한 - 남겨 둔 몫) */
    public int routineCallLimit() {
        return Math.max(0, dailyLimit - highPriorityReserveCallCount);
    }

    public boolean isDailyLimitReached() {
        return seoulDate != null && usedCallCount >= dailyLimit;
    }

    /** 남겨 둔 몫만 남아 먼저 할 기사만 요약 중인지 */
    public boolean isRoutineHeld() {
        return seoulDate != null && usedCallCount >= routineCallLimit();
    }

    /**
     * 대기 기사 1건의 쉬는 사유: AI 예산 소진 > 하루 상한 > (평소 기사만) 남겨 둔 몫
     * 마지막 틱이 오늘(서울 날짜)이 아니면 없음 (날짜가 바뀌어 곧 다시 요약)
     */
    public Optional<SummaryPendingReason> findPendingReason(boolean isHighPriorityArticle, LocalDate today) {
        if (seoulDate == null || !seoulDate.equals(today)) {
            return Optional.empty();
        }
        if (isAiBudgetExhausted) {
            return Optional.of(SummaryPendingReason.AI_BUDGET);
        }
        if (isDailyLimitReached() || (!isHighPriorityArticle && isRoutineHeld())) {
            return Optional.of(SummaryPendingReason.DAILY_LIMIT);
        }
        return Optional.empty();
    }
}
