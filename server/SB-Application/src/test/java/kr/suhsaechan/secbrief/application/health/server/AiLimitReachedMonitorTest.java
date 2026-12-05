package kr.suhsaechan.secbrief.application.health.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryDailyUsage;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryUsageBoard;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.application.ai.AiMonthlyBudgetStatus;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthCheckRules;
import kr.suhsaechan.secbrief.application.health.HealthCheckTickCache;
import kr.suhsaechan.secbrief.application.paper.PaperSummaryProcessService;
import org.junit.jupiter.api.Test;

/**
 * AI 예산·한도 도달 판정: 대상 4개, 어제 사용량은 보지 않음
 */
class AiLimitReachedMonitorTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");
    private static final LocalDate TODAY = LocalDate.parse("2026-12-05");

    private final AiBudgetGuard aiBudgetGuard = mock(AiBudgetGuard.class);
    private final PaperSummaryProcessService paperSummaryProcessService = mock(PaperSummaryProcessService.class);
    private final ArticleSummaryUsageBoard usageBoard = new ArticleSummaryUsageBoard();
    private final AiLimitReachedMonitor monitor = new AiLimitReachedMonitor(aiBudgetGuard, paperSummaryProcessService, usageBoard);

    @Test
    void reportsOnlyReachedTargets() {
        when(aiBudgetGuard.findMonthlyBudgetStatus()).thenReturn(new AiMonthlyBudgetStatus(BigDecimal.ONE, BigDecimal.TEN, false));
        when(aiBudgetGuard.isDailyBudgetReached()).thenReturn(true);
        usageBoard.publish(new ArticleSummaryDailyUsage(TODAY, 100, 100, 0, null, NOW, false));

        assertThat(findAbnormalTargetKeys())
                .containsExactly(AiLimitReachedMonitor.DAILY_BUDGET_TARGET_KEY, AiLimitReachedMonitor.SUMMARY_LIMIT_TARGET_KEY);
    }

    @Test
    void ignoresYesterdayUsage() {
        when(aiBudgetGuard.findMonthlyBudgetStatus()).thenReturn(new AiMonthlyBudgetStatus(BigDecimal.ONE, BigDecimal.TEN, false));
        usageBoard.publish(new ArticleSummaryDailyUsage(TODAY.minusDays(1), 100, 100, 0, null, NOW, false));

        assertThat(findAbnormalTargetKeys()).isEmpty();
    }

    @Test
    void alertsOncePerSeoulDay() {
        // 서울 12-05 12:00 알림 > 같은 날 23:59 는 막고 다음 날 00:00 부터 허용
        assertThat(monitor.isRenotificationBlocked(NOW, Instant.parse("2026-12-05T14:59:00Z"), Duration.ofMinutes(360))).isTrue();
        assertThat(monitor.isRenotificationBlocked(NOW, Instant.parse("2026-12-05T15:00:00Z"), Duration.ofMinutes(360))).isFalse();
    }

    private List<String> findAbnormalTargetKeys() {
        return monitor.check(new HealthCheckContext(NOW, monitor.monitorCode(),
                        new HealthCheckRules(Map.of(), monitorCode -> BigDecimal.ZERO), new HealthCheckTickCache())).stream()
                .filter(HealthCheckResult::isAbnormal)
                .map(HealthCheckResult::targetKey)
                .toList();
    }
}
