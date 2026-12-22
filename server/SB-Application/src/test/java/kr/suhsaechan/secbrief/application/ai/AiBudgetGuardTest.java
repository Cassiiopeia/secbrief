package kr.suhsaechan.secbrief.application.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallLogQueryService;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallSummary;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * AI 예산 2개 (하루·이번 달): 음수면 확인하지 않음, 0 이상이면 추정 비용이 상한에 닿았을 때 소진, 집계 실패는 통과
 * 이번 달 예산은 관리자 화면에 사용액도 보여 줌 (#252)
 */
class AiBudgetGuardTest {

    private final SystemConfigService systemConfigService = mock(SystemConfigService.class);
    private final AiCallLogQueryService aiCallLogQueryService = mock(AiCallLogQueryService.class);
    private final AiBudgetGuard guard = new AiBudgetGuard(systemConfigService, aiCallLogQueryService);

    // 하루 예산 시험은 이번 달 예산을 끈 상태에서
    @BeforeEach
    void turnOffMonthlyBudget() {
        givenMonthlyBudget("-1");
    }

    @Test
    void isExhaustedWhenTodayCostReachesBudget() {
        givenBudget("1.5");
        givenTodayCost("1.500000");

        assertThat(guard.isBudgetExhausted()).isTrue();
    }

    @Test
    void zeroBudgetStopsAiEvenWithoutAnyCall() {
        // 0: 오늘 기록이 없어도(합계 null) 상한에 닿은 것으로 봄 (AI 처리 멈춤 스위치)
        givenBudget("0");
        when(aiCallLogQueryService.summarizeToday()).thenReturn(new AiCallSummary(0L, null, null, null, null));

        assertThat(guard.isBudgetExhausted()).isTrue();
    }

    @Test
    void isExhaustedWhenMonthCostReachesMonthlyBudget() {
        givenBudget("-1");
        givenMonthlyBudget("50");
        givenMonthCost("50.000000");

        assertThat(guard.isBudgetExhausted()).isTrue();
        assertThat(guard.findMonthlyBudgetStatus())
                .isEqualTo(new AiMonthlyBudgetStatus(new BigDecimal("50.000000"), new BigDecimal("50"), true));
    }

    private void givenMonthlyBudget(String monthlyBudgetUsd) {
        when(systemConfigService.getDecimal(ConfigKey.AI_MONTHLY_BUDGET_USD)).thenReturn(new BigDecimal(monthlyBudgetUsd));
    }

    private void givenMonthCost(String monthCostUsd) {
        when(aiCallLogQueryService.summarizeThisMonth())
                .thenReturn(new AiCallSummary(10L, 10L, 1000L, 500L, new BigDecimal(monthCostUsd)));
    }

    private void givenBudget(String dailyBudgetUsd) {
        when(systemConfigService.getDecimal(ConfigKey.AI_DAILY_BUDGET_USD)).thenReturn(new BigDecimal(dailyBudgetUsd));
    }

    private void givenTodayCost(String todayCostUsd) {
        when(aiCallLogQueryService.summarizeToday())
                .thenReturn(new AiCallSummary(10L, 10L, 1000L, 500L, new BigDecimal(todayCostUsd)));
    }
}
