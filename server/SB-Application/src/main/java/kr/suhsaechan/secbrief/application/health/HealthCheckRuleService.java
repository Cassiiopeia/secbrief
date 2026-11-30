package kr.suhsaechan.secbrief.application.health;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.config.ConfigValueCheck;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.config.SystemConfigValueValidator;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.operation.health.HealthCheckRule;
import kr.suhsaechan.secbrief.operation.health.HealthCheckRuleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이상 감지 기준: 판정용 기준 묶음 읽기, 대상별 켜기·기준값 조정 (검증 > 저장, 기본값과 같으면 행 삭제 > 관리자 기록)
 * 기준값 범위는 감시 항목의 기본값 설정(ConfigKey) 규칙을 그대로 씀
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckRuleService {

    private final HealthCheckRuleRepository healthCheckRuleRepository;
    private final HealthMonitorRegistry healthMonitorRegistry;
    private final SystemConfigService systemConfigService;
    private final AdminAuditService adminAuditService;

    @Transactional(readOnly = true)
    public HealthCheckRules loadRules() {
        Map<String, HealthCheckRule> ruleByKey = healthCheckRuleRepository.findAll().stream()
                .collect(Collectors.toMap(rule -> HealthCheckRules.toRuleKey(rule.getMonitorCode(), rule.getTargetKey()),
                        Function.identity()));
        return new HealthCheckRules(ruleByKey, this::findDefaultThreshold);
    }

    /** 감시 항목의 기본 기준값 (설정 화면 값, 모르는 code·기준값 없는 감시는 0) */
    public BigDecimal findDefaultThreshold(String monitorCode) {
        return healthMonitorRegistry.find(monitorCode)
                .filter(HealthMonitor::hasAdjustableThreshold)
                .map(monitor -> systemConfigService.getDecimal(monitor.thresholdConfigKey()))
                .orElse(BigDecimal.ZERO);
    }

    /**
     * 대상별 조정: 감시 항목 확인 > 기준값 검증(빈 값 = 기본값) > 저장 또는 삭제 > 바뀌었으면 관리자 기록. 반환은 실제로 바뀌었는지
     */
    @Transactional
    public boolean updateRule(String monitorCode, String targetKey, boolean isEnabled, String thresholdText, String actor) {
        HealthMonitor monitor = healthMonitorRegistry.find(monitorCode)
                .orElseThrow(() -> new CustomException(ErrorCode.HEALTH_MONITOR_UNKNOWN));
        BigDecimal thresholdValue = toThresholdValue(monitor, thresholdText);
        HealthCheckRule rule = healthCheckRuleRepository.findByMonitorCodeAndTargetKey(monitorCode, targetKey)
                .orElseGet(() -> HealthCheckRule.create(monitorCode, targetKey));
        boolean isPreviouslyEnabled = rule.getId() == null || rule.isEnabled();
        BigDecimal previousThreshold = rule.getId() == null ? null : rule.getThresholdValue();
        if (isPreviouslyEnabled == isEnabled && isSameNumber(previousThreshold, thresholdValue)) {
            return false;
        }
        rule.change(isEnabled, thresholdValue, actor);
        if (rule.isSameAsDefault()) {
            if (rule.getId() != null) {
                healthCheckRuleRepository.delete(rule);
            }
        } else {
            healthCheckRuleRepository.save(rule);
        }
        String detail = "enabled " + isPreviouslyEnabled + " > " + isEnabled + ", threshold " + toDisplay(previousThreshold)
                + " > " + toDisplay(thresholdValue);
        adminAuditService.record(actor, AdminAuditAction.HEALTH_RULE_UPDATE, monitorCode + ":" + targetKey, detail);
        log.info("[health rule] updated : monitor={}, target={}, {}", monitorCode, targetKey, detail);
        return true;
    }

    // 빈 값은 기본값(null), 그 밖은 기본값 설정의 값 규칙으로 검사
    private static BigDecimal toThresholdValue(HealthMonitor monitor, String thresholdText) {
        if (thresholdText == null || thresholdText.isBlank()) {
            return null;
        }
        if (!monitor.hasAdjustableThreshold()) {
            throw new CustomException(ErrorCode.HEALTH_RULE_THRESHOLD_INVALID, "monitor=" + monitor.monitorCode());
        }
        ConfigValueCheck check = SystemConfigValueValidator.check(monitor.thresholdConfigKey(), thresholdText.strip());
        if (!check.isAccepted()) {
            throw new CustomException(ErrorCode.HEALTH_RULE_THRESHOLD_INVALID, "monitor=" + monitor.monitorCode());
        }
        return new BigDecimal(check.normalizedValue());
    }

    private static boolean isSameNumber(BigDecimal left, BigDecimal right) {
        return Objects.equals(left, right) || (left != null && right != null && left.compareTo(right) == 0);
    }

    private static String toDisplay(BigDecimal threshold) {
        return threshold == null ? "default" : threshold.stripTrailingZeros().toPlainString();
    }
}
