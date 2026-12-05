package kr.suhsaechan.secbrief.advisory.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/**
 * 요약 대기 사유: AI 예산 > 하루 상한 > 평소 기사만 남겨 둔 몫, 지난 날짜·틱 전에는 사유 없음 (#252)
 */
class ArticleSummaryDailyUsageTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 3);
    private static final Instant REACHED_AT = Instant.parse("2026-12-02T20:00:00Z");

    @Test
    void hasNoReasonWhileUnderRoutineLimit() {
        ArticleSummaryDailyUsage usage = usage(799, false);

        assertThat(usage.routineCallLimit()).isEqualTo(800);
        assertThat(usage.findPendingReason(false, TODAY)).isEmpty();
        assertThat(usage.findPendingReason(true, TODAY)).isEmpty();
    }

    @Test
    void holdsOnlyRoutineArticlesInsideReserve() {
        ArticleSummaryDailyUsage usage = usage(800, false);

        assertThat(usage.isRoutineHeld()).isTrue();
        assertThat(usage.findPendingReason(false, TODAY)).contains(SummaryPendingReason.DAILY_LIMIT);
        assertThat(usage.findPendingReason(true, TODAY)).isEmpty();
    }

    @Test
    void holdsEveryArticleAtDailyLimit() {
        ArticleSummaryDailyUsage usage = usage(1000, false);

        assertThat(usage.isDailyLimitReached()).isTrue();
        assertThat(usage.findPendingReason(true, TODAY)).contains(SummaryPendingReason.DAILY_LIMIT);
    }

    @Test
    void budgetReasonComesFirst() {
        assertThat(usage(1000, true).findPendingReason(true, TODAY)).contains(SummaryPendingReason.AI_BUDGET);
    }

    @Test
    void hasNoReasonOnAnotherDayOrBeforeFirstTick() {
        assertThat(usage(1000, true).findPendingReason(false, TODAY.plusDays(1))).isEmpty();
        assertThat(ArticleSummaryDailyUsage.notStarted().findPendingReason(false, TODAY)).isEmpty();
    }

    // 하루 상한 1000, 먼저 할 기사 몫 200
    private static ArticleSummaryDailyUsage usage(int usedCallCount, boolean isAiBudgetExhausted) {
        return new ArticleSummaryDailyUsage(TODAY, usedCallCount, 1000, 200, REACHED_AT, null, isAiBudgetExhausted);
    }
}
