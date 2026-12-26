package kr.suhsaechan.secbrief.application.health.server;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.repository.CollectRunRepository;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 수집 전체 실패 (COLLECT_ALL_FAILING, #267): 최근 2시간 끝난 수집 5회 이상 + 성공 0회 > 심각, 기준값 없음
 * 출처 1곳의 실패는 SOURCE_COLLECT_FAILING 담당
 */
@Component
@RequiredArgsConstructor
public class CollectAllFailingMonitor implements HealthMonitor {

    public static final String MONITOR_CODE = "COLLECT_ALL_FAILING";
    private static final String TARGET_KEY = "ALL_SOURCES";
    private static final String TARGET_LABEL = "전체 수집";
    private static final Duration CHECK_WINDOW = Duration.ofHours(2);
    private static final int MINIMUM_RUN_COUNT = 5;

    private final CollectRunRepository collectRunRepository;

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    // 수집 전체 실패: 밤에도 바로
    @Override
    public boolean isNightAlertTarget(String targetLabel) {
        return true;
    }

    @Override
    public String monitorLabel() {
        return "수집 전체 실패";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return null;
    }

    @Override
    public String findTargetAdminPath(String targetKey) {
        return "/admin/sources";
    }

    @Override
    public List<HealthCheckResult> check(HealthCheckContext context) {
        if (!context.isEnabledFor(TARGET_KEY)) {
            return List.of();
        }
        Instant from = context.now().minus(CHECK_WINDOW);
        long successCount = collectRunRepository.countByStatusAndStartedAtAfter(CollectStatus.SUCCESS, from);
        long failureCount = collectRunRepository.countByStatusAndStartedAtAfter(CollectStatus.FAILED, from);
        String summary = "최근 2시간 수집 성공 " + successCount + "회, 실패 " + failureCount + "회예요.";
        boolean isAllFailing = successCount == 0 && failureCount >= MINIMUM_RUN_COUNT;
        return List.of(isAllFailing
                ? HealthCheckResult.abnormal(TARGET_KEY, TARGET_LABEL, HealthSeverity.CRITICAL, summary, "")
                : HealthCheckResult.normal(TARGET_KEY, TARGET_LABEL, summary, ""));
    }
}
