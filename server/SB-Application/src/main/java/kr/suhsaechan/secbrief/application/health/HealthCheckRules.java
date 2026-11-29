package kr.suhsaechan.secbrief.application.health;

import java.math.BigDecimal;
import java.util.Map;
import java.util.function.Function;
import kr.suhsaechan.secbrief.operation.health.HealthCheckRule;

/**
 * 판정 1회의 기준 묶음: (감시 항목, 대상) > 조정 행, 감시 항목 > 기본 기준값
 * 조정 행이 없거나 기준값이 null 이면 기본값
 */
public final class HealthCheckRules {

    private final Map<String, HealthCheckRule> ruleByMonitorAndTarget;
    private final Function<String, BigDecimal> defaultThresholdByMonitorCode;

    public HealthCheckRules(Map<String, HealthCheckRule> ruleByMonitorAndTarget,
                            Function<String, BigDecimal> defaultThresholdByMonitorCode) {
        this.ruleByMonitorAndTarget = Map.copyOf(ruleByMonitorAndTarget);
        this.defaultThresholdByMonitorCode = defaultThresholdByMonitorCode;
    }

    /** 조정 행 찾기 키: 감시 항목 code + 대상 */
    public static String toRuleKey(String monitorCode, String targetKey) {
        return monitorCode + "|" + targetKey;
    }

    public boolean isEnabled(String monitorCode, String targetKey) {
        HealthCheckRule rule = ruleByMonitorAndTarget.get(toRuleKey(monitorCode, targetKey));
        return rule == null || rule.isEnabled();
    }

    public BigDecimal thresholdOf(String monitorCode, String targetKey) {
        HealthCheckRule rule = ruleByMonitorAndTarget.get(toRuleKey(monitorCode, targetKey));
        return rule != null && rule.getThresholdValue() != null
                ? rule.getThresholdValue()
                : defaultThresholdByMonitorCode.apply(monitorCode);
    }

    /** 대상에 조정한 기준값이 있는지 (화면: 기본값 / 조정함 표시) */
    public BigDecimal findAdjustedThreshold(String monitorCode, String targetKey) {
        HealthCheckRule rule = ruleByMonitorAndTarget.get(toRuleKey(monitorCode, targetKey));
        return rule == null ? null : rule.getThresholdValue();
    }
}
