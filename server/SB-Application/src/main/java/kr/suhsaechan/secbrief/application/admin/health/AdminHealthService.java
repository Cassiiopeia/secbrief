package kr.suhsaechan.secbrief.application.admin.health;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.health.HealthCheckRuleService;
import kr.suhsaechan.secbrief.application.health.HealthMonitorRegistry;
import kr.suhsaechan.secbrief.application.health.sourcechange.SourceChangeTrackingMonitor;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDispatchRecorder;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertSubscriptionService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.operation.health.HealthAlert;
import kr.suhsaechan.secbrief.operation.health.HealthAlertRepository;
import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이상 감지 화면 조회: 상태 탭·건수, 감지 항목 표, 알림 기기·최근 보낸 알림, 감시 항목 안내, 대시보드 처리 대기 신호, 출처 표 배지
 */
@Service
@RequiredArgsConstructor
public class AdminHealthService {

    // 상태별 표 최대 행, 최근 보낸 알림 수, 회복 탭 기간
    private static final int MAXIMUM_ALERT_ROW_COUNT = 100;
    private static final int RECENT_DISPATCH_COUNT = 10;
    private static final Duration RECENT_RESOLVED_PERIOD = Duration.ofDays(7);
    private static final String NO_THRESHOLD_LABEL = "기준값 없음 (실패하면 바로 알려요)";
    // 대시보드에 따로 신호가 있는 감시 (원문 변경 추적 실패 #153): 처리 대기 줄에서 빼 같은 일을 두 줄로 보이지 않게
    private static final Set<String> MONITOR_CODES_WITH_OWN_DASHBOARD_SIGNAL =
            Set.of(SourceChangeTrackingMonitor.MONITOR_CODE);
    private static final EnumSet<HealthAlertStatus> ACTIVE_STATUSES =
            EnumSet.of(HealthAlertStatus.PENDING, HealthAlertStatus.ACKNOWLEDGED, HealthAlertStatus.IGNORED);

    private final HealthAlertRepository healthAlertRepository;
    private final HealthMonitorRegistry healthMonitorRegistry;
    private final HealthCheckRuleService healthCheckRuleService;
    private final OperatorAlertSubscriptionService operatorAlertSubscriptionService;
    private final OperatorAlertDispatchRecorder operatorAlertDispatchRecorder;
    private final SystemConfigService systemConfigService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminHealthOverview loadOverview(HealthAlertStatus selectedStatus) {
        Instant now = clock.instant();
        List<AdminHealthStatusTab> statusTabs = Arrays.stream(HealthAlertStatus.values())
                .map(status -> new AdminHealthStatusTab(status, AdminHealthLabels.ofStatus(status), countOf(status, now)))
                .toList();
        List<AdminHealthAlertRow> alertRows = healthAlertRepository
                .findByStatusOrderByLastSeenAtDesc(selectedStatus, Limit.of(MAXIMUM_ALERT_ROW_COUNT)).stream()
                .map(this::toRow)
                .toList();
        return new AdminHealthOverview(selectedStatus, statusTabs, alertRows,
                systemConfigService.getBoolean(ConfigKey.HEALTH_CHECK_ENABLED),
                systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED),
                operatorAlertSubscriptionService.findAllDevices(),
                operatorAlertDispatchRecorder.findRecentDispatches(RECENT_DISPATCH_COUNT), loadMonitorRows());
    }

    /** 대상 1곳 감지 기록 (출처 상태 화면, 최근 감지순) */
    @Transactional(readOnly = true)
    public List<AdminHealthAlertRow> findAlertHistory(String targetKey, int limit) {
        return healthAlertRepository.findByTargetKeyOrderByFirstSeenAtDesc(targetKey, Limit.of(limit)).stream()
                .map(this::toRow)
                .toList();
    }

    /** 처리 대기 항목 (대시보드 확인할 일, 심각한 것 먼저) */
    @Transactional(readOnly = true)
    public List<AdminHealthAlertRow> findPendingAlerts() {
        return healthAlertRepository.findByStatusOrderByLastSeenAtDesc(HealthAlertStatus.PENDING,
                        Limit.of(MAXIMUM_ALERT_ROW_COUNT)).stream()
                .filter(alert -> !MONITOR_CODES_WITH_OWN_DASHBOARD_SIGNAL.contains(alert.getMonitorCode()))
                .map(this::toRow)
                .sorted((left, right) -> Boolean.compare(right.isCritical(), left.isCritical()))
                .toList();
    }

    /** 대상 키 > 회복 전 항목 (출처 표 배지) */
    @Transactional(readOnly = true)
    public Map<String, List<AdminHealthAlertRow>> findActiveAlertsByTarget() {
        return healthAlertRepository.findByStatusIn(ACTIVE_STATUSES).stream()
                .map(this::toRow)
                .collect(Collectors.groupingBy(AdminHealthAlertRow::targetKey));
    }

    public List<AdminHealthMonitorRow> loadMonitorRows() {
        return healthMonitorRegistry.findAll().stream()
                .map(monitor -> monitor.hasAdjustableThreshold()
                        ? new AdminHealthMonitorRow(monitor.monitorCode(), monitor.monitorLabel(),
                                monitor.thresholdConfigKey().getLabel(),
                                healthCheckRuleService.findDefaultThreshold(monitor.monitorCode()).stripTrailingZeros().toPlainString())
                        : new AdminHealthMonitorRow(monitor.monitorCode(), monitor.monitorLabel(), NO_THRESHOLD_LABEL, "-"))
                .toList();
    }

    // 회복은 최근 7일만 셈 (쌓인 전체 기록은 탭 숫자로 의미가 없음)
    private long countOf(HealthAlertStatus status, Instant now) {
        return status == HealthAlertStatus.RESOLVED
                ? healthAlertRepository.countByStatusAndResolvedAtAfter(status, now.minus(RECENT_RESOLVED_PERIOD))
                : healthAlertRepository.countByStatus(status);
    }

    private AdminHealthAlertRow toRow(HealthAlert alert) {
        return new AdminHealthAlertRow(alert.getId(), alert.getMonitorCode(), healthMonitorRegistry.labelOf(alert.getMonitorCode()),
                alert.getTargetKey(), alert.getTargetLabel(),
                healthMonitorRegistry.findTargetAdminPath(alert.getMonitorCode(), alert.getTargetKey()), alert.getSeverity(),
                alert.getStatus(), alert.getSummary(), alert.getEvidence(), alert.getFirstSeenAt(), alert.getLastSeenAt(),
                alert.getHandledBy(), alert.getHandledAt(), alert.getMutedUntil(), alert.getResolvedAt(), alert.getNotifiedCount());
    }
}
