package kr.suhsaechan.secbrief.application.health;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertNotifier;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 이상 감지 틱: 기준 묶음 읽기 > 감시 항목마다 판정 > 상태 반영 > 운영자 알림 (설정에서 끄면 쉼)
 * 감시 항목마다 격리 (한 항목 판정이 실패해도 다른 항목은 돌고, 실패한 항목의 기존 감지는 회복 처리하지 않음)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthCheckRunner {

    private final HealthMonitorRegistry healthMonitorRegistry;
    private final HealthCheckRuleService healthCheckRuleService;
    private final HealthAlertLifecycle healthAlertLifecycle;
    private final OperatorAlertNotifier operatorAlertNotifier;
    private final SystemConfigService systemConfigService;
    private final Clock clock;

    public void runChecks() {
        if (!systemConfigService.getBoolean(ConfigKey.HEALTH_CHECK_ENABLED)) {
            return;
        }
        Instant now = clock.instant();
        HealthCheckRules rules = healthCheckRuleService.loadRules();
        Duration notificationCooldown =
                Duration.ofMinutes(systemConfigService.getInt(ConfigKey.OPERATOR_ALERT_COOLDOWN_MINUTES));
        HealthCheckTickCache tickCache = new HealthCheckTickCache();
        for (HealthMonitor monitor : healthMonitorRegistry.findAll()) {
            try {
                List<HealthCheckResult> results =
                        monitor.check(new HealthCheckContext(now, monitor.monitorCode(), rules, tickCache));
                healthAlertLifecycle.apply(monitor.monitorCode(), results, now, notificationCooldown);
            } catch (RuntimeException exception) {
                log.warn("[health check] failed 500 : monitor={}, cause={}", monitor.monitorCode(),
                        exception.getClass().getSimpleName());
            }
        }
        try {
            operatorAlertNotifier.notifyDueAlerts(now);
        } catch (RuntimeException exception) {
            log.warn("[health check] notify failed 500 : cause={}", exception.getClass().getSimpleName());
        }
    }

    /**
     * 대상 1곳 지금 판정 미리 보기 (관리자 출처 상태 화면): 감시 항목마다 결과 (감시를 끈 항목·판정 실패는 결과 없음)
     */
    public List<HealthCheckPreview> previewTarget(String targetKey) {
        Instant now = clock.instant();
        HealthCheckRules rules = healthCheckRuleService.loadRules();
        HealthCheckTickCache tickCache = new HealthCheckTickCache();
        List<HealthCheckPreview> previews = new ArrayList<>();
        for (HealthMonitor monitor : healthMonitorRegistry.findAll()) {
            HealthCheckResult targetResult = null;
            try {
                targetResult = monitor.check(new HealthCheckContext(now, monitor.monitorCode(), rules, tickCache)).stream()
                        .filter(result -> result.targetKey().equals(targetKey))
                        .findFirst()
                        .orElse(null);
            } catch (RuntimeException exception) {
                log.warn("[health check] preview failed 500 : monitor={}, cause={}", monitor.monitorCode(),
                        exception.getClass().getSimpleName());
            }
            previews.add(new HealthCheckPreview(monitor, rules.isEnabled(monitor.monitorCode(), targetKey),
                    rules.thresholdOf(monitor.monitorCode(), targetKey),
                    rules.findAdjustedThreshold(monitor.monitorCode(), targetKey), targetResult));
        }
        return previews;
    }
}
