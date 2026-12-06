package kr.suhsaechan.secbrief.application.admin.health;

import kr.suhsaechan.secbrief.application.operatoralert.ControlTowerOperatorAlertChannel;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.application.health.HealthCheckRuleService;
import kr.suhsaechan.secbrief.application.health.HealthIncidentLifecycle;
import kr.suhsaechan.secbrief.application.health.HealthMonitorRegistry;
import kr.suhsaechan.secbrief.application.health.HealthReviewKindHandler;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDispatchRecorder;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertSubscriptionService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.common.review.ReviewKind;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthIncidentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 이상 감지 화면 조회: 진행 중·최근 회복 기록 (+ 검토 큐 처리 상태), 알림 기기·최근 보낸 알림, 감시 항목 안내, 출처 표 배지, 출처 감지 기록
 * 운영자 처리 버튼은 공통 검토 큐 화면 (/admin/reviews/OPERATION_HEALTH)
 */
@Service
@RequiredArgsConstructor
public class AdminHealthService {

    // 최근 회복 표 최대 행·기간, 최근 보낸 알림 수
    private static final int MAXIMUM_RESOLVED_ROW_COUNT = 50;
    private static final Duration RECENT_RESOLVED_PERIOD = Duration.ofDays(7);
    private static final int RECENT_DISPATCH_COUNT = 10;
    // 서버 오류 요약 기간·최대 행 (#267)
    private static final Duration SERVER_ERROR_SUMMARY_PERIOD = Duration.ofHours(24);
    private static final int SERVER_ERROR_ROW_COUNT = 20;
    private static final String NO_THRESHOLD_LABEL = "기준값 없음 (실패하면 바로 알려요)";
    // 검토 큐 처리 상태 이름 (처리 동작 code > 이름: 확인, 자동 회복)
    private static final Map<String, String> RESOLUTION_LABEL_BY_ACTION =
            Map.of(HealthReviewKindHandler.ACKNOWLEDGE_ACTION, "확인함", HealthIncidentLifecycle.RECOVER_ACTION, "회복해 닫힘",
                    HealthIncidentLifecycle.DOWNGRADE_TO_NOTICE_ACTION, "참고로 낮춤");

    private final HealthIncidentRepository healthIncidentRepository;
    private final ReviewItemRepository reviewItemRepository;
    private final HealthMonitorRegistry healthMonitorRegistry;
    private final HealthCheckRuleService healthCheckRuleService;
    private final OperatorAlertSubscriptionService operatorAlertSubscriptionService;
    private final OperatorAlertDispatchRecorder operatorAlertDispatchRecorder;
    private final SystemConfigService systemConfigService;
    private final ServerErrorBucketRepository serverErrorBucketRepository;
    private final ControlTowerOperatorAlertChannel controlTowerOperatorAlertChannel;
    private final Clock clock;

    @Transactional(readOnly = true)
    public AdminHealthOverview loadOverview() {
        List<HealthIncident> activeIncidents = healthIncidentRepository.findByResolvedAtIsNullOrderByLastSeenAtDesc();
        List<HealthIncident> resolvedIncidents = healthIncidentRepository.findByResolvedAtAfterOrderByResolvedAtDesc(
                clock.instant().minus(RECENT_RESOLVED_PERIOD), Limit.of(MAXIMUM_RESOLVED_ROW_COUNT));
        Map<Long, ReviewItem> reviewItemById = findReviewItems(Stream.concat(activeIncidents.stream(), resolvedIncidents.stream()).toList());
        List<AdminHealthIncidentRow> allActiveRows = toRows(activeIncidents, reviewItemById);
        List<AdminHealthIncidentRow> activeRows = allActiveRows.stream().filter(row -> !row.isNotice()).toList();
        List<AdminHealthIncidentRow> noticeRows = allActiveRows.stream().filter(AdminHealthIncidentRow::isNotice).toList();
        return new AdminHealthOverview(activeRows, noticeRows, toRows(resolvedIncidents, reviewItemById),
                activeRows.stream().filter(AdminHealthIncidentRow::isReviewPending).count(),
                ReviewKind.COMMON_ADMIN_PATH_PREFIX + HealthReviewKindHandler.KIND_CODE,
                systemConfigService.getBoolean(ConfigKey.HEALTH_CHECK_ENABLED),
                systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED),
                operatorAlertSubscriptionService.findAllDevices(),
                operatorAlertDispatchRecorder.findRecentDispatches(RECENT_DISPATCH_COUNT), loadMonitorRows(),
                serverErrorBucketRepository.findTopSince(clock.instant().minus(SERVER_ERROR_SUMMARY_PERIOD), SERVER_ERROR_ROW_COUNT),
                controlTowerOperatorAlertChannel.isConfigured());
    }

    /** 대상 1곳 감지 기록 (출처 상태 화면, 최근 감지순) */
    @Transactional(readOnly = true)
    public List<AdminHealthIncidentRow> findIncidentHistory(String targetKey, int limit) {
        List<HealthIncident> incidents = healthIncidentRepository.findByTargetKeyOrderByFirstSeenAtDesc(targetKey, Limit.of(limit));
        return toRows(incidents, findReviewItems(incidents));
    }

    /** 대상 키 > 진행 중 기록 (출처 표 배지) */
    @Transactional(readOnly = true)
    public Map<String, List<AdminHealthIncidentRow>> findActiveIncidentsByTarget() {
        List<HealthIncident> activeIncidents = healthIncidentRepository.findByResolvedAtIsNullOrderByLastSeenAtDesc();
        return toRows(activeIncidents, findReviewItems(activeIncidents)).stream()
                .collect(Collectors.groupingBy(AdminHealthIncidentRow::targetKey));
    }

    public List<AdminHealthMonitorRow> loadMonitorRows() {
        return healthMonitorRegistry.findAll().stream()
                .map(monitor -> monitor.hasAdjustableThreshold()
                        ? new AdminHealthMonitorRow(monitor.monitorCode(), monitor.monitorLabel(),
                                monitor.thresholdConfigKey().getLabel(),
                                healthCheckRuleService.findDefaultThreshold(monitor.monitorCode()).stripTrailingZeros().toPlainString(),
                                monitor.isOperatorAlertTarget())
                        : new AdminHealthMonitorRow(monitor.monitorCode(), monitor.monitorLabel(), NO_THRESHOLD_LABEL, "-",
                                monitor.isOperatorAlertTarget()))
                .toList();
    }

    private Map<Long, ReviewItem> findReviewItems(Collection<HealthIncident> incidents) {
        return reviewItemRepository.findAllById(incidents.stream().map(HealthIncident::getReviewItemId)
                        .filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(ReviewItem::getId, Function.identity()));
    }

    private List<AdminHealthIncidentRow> toRows(List<HealthIncident> incidents, Map<Long, ReviewItem> reviewItemById) {
        return incidents.stream().map(incident -> toRow(incident, reviewItemById.get(incident.getReviewItemId()))).toList();
    }

    private AdminHealthIncidentRow toRow(HealthIncident incident, ReviewItem reviewItem) {
        return new AdminHealthIncidentRow(incident.getId(), incident.getMonitorCode(),
                healthMonitorRegistry.labelOf(incident.getMonitorCode()), incident.getTargetKey(), incident.getTargetLabel(),
                healthMonitorRegistry.findTargetAdminPath(incident.getMonitorCode(), incident.getTargetKey()),
                incident.getSeverity(), incident.getSummary(), incident.getEvidence(), incident.getFirstSeenAt(),
                incident.getLastSeenAt(), incident.getResolvedAt(), incident.getNotifiedCount(), incident.getReviewItemId(),
                toReviewStatusLabel(reviewItem), reviewItem != null && reviewItem.isPending());
    }

    // 검토 큐 상태 > 화면 이름: 대기 / 무시 중 / 처리(동작 이름)
    private static String toReviewStatusLabel(ReviewItem reviewItem) {
        if (reviewItem == null) {
            return "-";
        }
        return switch (reviewItem.getStatus()) {
            case PENDING -> "처리 대기";
            case IGNORED -> "무시 중";
            case RESOLVED -> RESOLUTION_LABEL_BY_ACTION.getOrDefault(reviewItem.getResolutionAction(), "처리함");
        };
    }
}
