package kr.suhsaechan.secbrief.application.ai;

import java.math.BigDecimal;

/**
 * 이번 달(서울 날짜) AI 예산 상태: 추정 사용액(집계 실패면 null), 예산(-1 이면 확인 끔), 소진 여부 (#252)
 */
public record AiMonthlyBudgetStatus(BigDecimal usedCostUsd, BigDecimal budgetUsd, boolean isExhausted) {

    public boolean isBudgetChecked() {
        return budgetUsd.signum() >= 0;
    }
}
