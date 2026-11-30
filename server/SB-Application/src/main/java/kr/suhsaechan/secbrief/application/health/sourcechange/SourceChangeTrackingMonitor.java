package kr.suhsaechan.secbrief.application.health.sourcechange;

import java.util.List;
import kr.suhsaechan.secbrief.application.admin.sourcechange.AdminSourceChangeService;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * NVD 원문 변경 추적 실패 (SOURCE_CHANGE_TRACKING_FAILING, #153 추적 기록 재사용): 마지막 시도 실패 또는 6시간 넘게 성공 없음 > 이상
 * 판정 기준은 AdminSourceChangeService 한 곳 (대시보드 신호와 같은 값), 기준값 없음
 */
@Component
public class SourceChangeTrackingMonitor implements HealthMonitor {

    public static final String MONITOR_CODE = "SOURCE_CHANGE_TRACKING_FAILING";
    private static final String TARGET_KEY = "NVD_CHANGE_TRACKING";
    private static final String TARGET_LABEL = "NVD 원문 변경 추적";
    private static final String TARGET_ADMIN_PATH = "/admin/source-changes";

    private final AdminSourceChangeService adminSourceChangeService;

    public SourceChangeTrackingMonitor(AdminSourceChangeService adminSourceChangeService) {
        this.adminSourceChangeService = adminSourceChangeService;
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "원문 변경 추적 실패";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return null;
    }

    @Override
    public String findTargetAdminPath(String targetKey) {
        return TARGET_ADMIN_PATH;
    }

    @Override
    public List<HealthCheckResult> check(HealthCheckContext context) {
        if (!context.isEnabledFor(TARGET_KEY)) {
            return List.of();
        }
        if (!adminSourceChangeService.isNvdTrackingFailing()) {
            return List.of(HealthCheckResult.normal(TARGET_KEY, TARGET_LABEL, "원문 변경 추적이 잘 돌고 있어요.", ""));
        }
        String lastErrorCode = adminSourceChangeService.findLastNvdFailureErrorCode();
        String summary = lastErrorCode != null
                ? "NVD 원문 변경 추적이 마지막에 실패했어요 (" + lastErrorCode + ")."
                : "NVD 원문 변경 추적이 6시간 넘게 성공하지 못했어요.";
        return List.of(HealthCheckResult.abnormal(TARGET_KEY, TARGET_LABEL, HealthSeverity.WARNING, summary,
                lastErrorCode == null ? "" : "마지막 에러 코드 " + lastErrorCode));
    }
}
