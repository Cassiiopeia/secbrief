package kr.suhsaechan.secbrief.application.health;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 감시 항목 1종의 판정 입력: 판정 시각, 대상별 켜기·기준값 (행이 없으면 켜짐 + 설정 기본값), 판정 1회 공용 재료
 */
public record HealthCheckContext(Instant now, String monitorCode, HealthCheckRules rules, HealthCheckTickCache tickCache) {

    public boolean isEnabledFor(String targetKey) {
        return rules.isEnabled(monitorCode, targetKey);
    }

    public BigDecimal thresholdOf(String targetKey) {
        return rules.thresholdOf(monitorCode, targetKey);
    }
}
