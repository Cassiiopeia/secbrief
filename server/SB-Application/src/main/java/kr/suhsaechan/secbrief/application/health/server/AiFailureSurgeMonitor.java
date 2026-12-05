package kr.suhsaechan.secbrief.application.health.server;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.ai.calllog.AiCallLogRepository;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * AI 호출 실패 급증 (AI_FAILURE_SURGE, #267): 최근 6시간 호출 20건 이상 + 실패율 >= 기준(%) > 이상
 */
@Component
@RequiredArgsConstructor
public class AiFailureSurgeMonitor implements HealthMonitor {

    public static final String MONITOR_CODE = "AI_FAILURE_SURGE";
    private static final String TARGET_KEY = "AI_CALL";
    private static final String TARGET_LABEL = "AI 호출";
    private static final Duration CHECK_WINDOW = Duration.ofHours(6);
    // 표본이 이보다 적으면 판정하지 않음
    private static final int MINIMUM_CALL_COUNT = 20;

    private final AiCallLogRepository aiCallLogRepository;

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "AI 처리 실패 급증";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_AI_FAILURE_PERCENT;
    }

    @Override
    public String findTargetAdminPath(String targetKey) {
        return "/admin/ai-calls";
    }

    @Override
    public List<HealthCheckResult> check(HealthCheckContext context) {
        if (!context.isEnabledFor(TARGET_KEY)) {
            return List.of();
        }
        Instant from = context.now().minus(CHECK_WINDOW);
        long callCount = aiCallLogRepository.countCallsSince(from);
        long failureCount = aiCallLogRepository.countFailuresSince(from);
        String summary = "최근 6시간 AI 호출 " + callCount + "건 중 " + failureCount + "건이 실패했어요.";
        boolean isSurge = callCount >= MINIMUM_CALL_COUNT
                && BigDecimal.valueOf(failureCount * 100)
                .compareTo(context.thresholdOf(TARGET_KEY).multiply(BigDecimal.valueOf(callCount))) >= 0;
        return List.of(isSurge
                ? HealthCheckResult.abnormal(TARGET_KEY, TARGET_LABEL, HealthSeverity.WARNING, summary, "")
                : HealthCheckResult.normal(TARGET_KEY, TARGET_LABEL, summary, ""));
    }
}
