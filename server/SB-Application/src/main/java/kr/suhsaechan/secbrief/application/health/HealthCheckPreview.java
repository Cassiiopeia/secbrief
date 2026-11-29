package kr.suhsaechan.secbrief.application.health;

import java.math.BigDecimal;

/**
 * 대상 1곳 x 감시 항목 1종 미리 보기: 감시 항목, 켜짐, 지금 쓰는 기준값, 조정한 기준값(없으면 null), 지금 판정(없으면 null)
 */
public record HealthCheckPreview(HealthMonitor monitor, boolean isEnabled, BigDecimal appliedThreshold,
                                 BigDecimal adjustedThreshold, HealthCheckResult result) {

    public boolean isAbnormal() {
        return result != null && result.isAbnormal();
    }

    /** 화면 표시용 기준값 (끝자리 0 없앰) */
    public String appliedThresholdText() {
        return appliedThreshold == null ? "" : appliedThreshold.stripTrailingZeros().toPlainString();
    }

    public String adjustedThresholdText() {
        return adjustedThreshold == null ? "" : adjustedThreshold.stripTrailingZeros().toPlainString();
    }
}
