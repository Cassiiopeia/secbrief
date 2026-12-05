package kr.suhsaechan.secbrief.application.ai;

import java.math.BigDecimal;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallLogQueryService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * AI 예산 확인 2개: 하루(AI_DAILY_BUDGET_USD)·이번 달(AI_MONTHLY_BUDGET_USD, #252) 추정 비용 합이 상한에 닿았는지
 * 제목 분석·기사 요약·논문 요약 공통, 음수(-1)면 그 예산은 확인하지 않음, 집계에 실패하면 통과 (예산 확인 장애가 AI 처리를 멈추지 않게)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiBudgetGuard {

    private final SystemConfigService systemConfigService;
    private final AiCallLogQueryService aiCallLogQueryService;

    /**
     * 하루 또는 이번 달 예산을 다 썼는지 (true 면 호출부가 이번 틱을 건너뜀, 로그 1줄)
     */
    public boolean isBudgetExhausted() {
        return isDailyBudgetExhausted() || isMonthlyBudgetExhausted();
    }

    /**
     * 이번 달(서울 날짜) 추정 비용 > 예산 대비 상태 (관리자 화면 "이번 달 $X 사용"과 소진 판정 공통)
     * 집계 실패는 사용액 null·소진 아님
     */
    public AiMonthlyBudgetStatus findMonthlyBudgetStatus() {
        BigDecimal monthlyBudgetUsd = systemConfigService.getDecimal(ConfigKey.AI_MONTHLY_BUDGET_USD);
        BigDecimal monthCostUsd;
        try {
            monthCostUsd = aiCallLogQueryService.summarizeThisMonth().totalEstimatedCostUsd();
        } catch (RuntimeException exception) {
            log.warn("[ai budget] monthly cost query failed, passing : cause={}", exception.getClass().getSimpleName());
            return new AiMonthlyBudgetStatus(null, monthlyBudgetUsd, false);
        }
        boolean isExhausted = monthlyBudgetUsd.signum() >= 0 && monthCostUsd.compareTo(monthlyBudgetUsd) >= 0;
        if (isExhausted) {
            log.info("[ai budget] skipped : monthly budget reached : budgetUsd={}, monthCostUsd={}",
                    monthlyBudgetUsd.toPlainString(), monthCostUsd.toPlainString());
        }
        return new AiMonthlyBudgetStatus(monthCostUsd, monthlyBudgetUsd, isExhausted);
    }

    /**
     * 하루 예산에 닿았는지 (감시용, 로그 없음. 끔(-1)·집계 실패는 false)
     */
    public boolean isDailyBudgetReached() {
        try {
            BigDecimal dailyBudgetUsd = systemConfigService.getDecimal(ConfigKey.AI_DAILY_BUDGET_USD);
            return dailyBudgetUsd.signum() >= 0
                    && aiCallLogQueryService.summarizeToday().totalEstimatedCostUsd().compareTo(dailyBudgetUsd) >= 0;
        } catch (RuntimeException exception) {
            log.warn("[ai budget] check failed, passing : cause={}", exception.getClass().getSimpleName());
            return false;
        }
    }

    // 예산 확인을 끈 달(-1)은 집계하지 않음
    private boolean isMonthlyBudgetExhausted() {
        if (systemConfigService.getDecimal(ConfigKey.AI_MONTHLY_BUDGET_USD).signum() < 0) {
            return false;
        }
        return findMonthlyBudgetStatus().isExhausted();
    }

    private boolean isDailyBudgetExhausted() {
        try {
            BigDecimal dailyBudgetUsd = systemConfigService.getDecimal(ConfigKey.AI_DAILY_BUDGET_USD);
            if (dailyBudgetUsd.signum() < 0) {
                return false;
            }
            BigDecimal todayCostUsd = aiCallLogQueryService.summarizeToday().totalEstimatedCostUsd();
            if (todayCostUsd.compareTo(dailyBudgetUsd) < 0) {
                return false;
            }
            log.info("[ai budget] skipped : daily budget reached : budgetUsd={}, todayCostUsd={}",
                    dailyBudgetUsd.toPlainString(), todayCostUsd.toPlainString());
            return true;
        } catch (RuntimeException exception) {
            log.warn("[ai budget] check failed, passing : cause={}", exception.getClass().getSimpleName());
            return false;
        }
    }
}
