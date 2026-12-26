package kr.suhsaechan.secbrief.application.health;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.common.review.ReviewActionLog;
import kr.suhsaechan.secbrief.common.review.ReviewActionLogRepository;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthIncidentRepository;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판정 결과 > 감지 기록 반영 (감시 항목 1종씩): 새 감지 열기 + 검토 큐 대상 · 계속 이상 갱신 + 근거 · 정상이 이어지면 회복 + 대기 대상 정리
 * 운영자 처리(확인·무시)는 공통 검토 큐 (kind OPERATION_HEALTH, HealthReviewKindHandler), 무시 기한이 지나면 다음 근거 때 큐가 다시 대기로
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HealthIncidentLifecycle {

    // 정상 판정이 이만큼 이어지면 회복 (판정 틱 10분 2번: 한 번 성공 뒤 다시 실패하는 깜빡임 거름)
    static final Duration RECOVERY_HOLD = Duration.ofMinutes(20);
    // 검토 큐 처리 기록의 자동 회복 동작 이름
    public static final String RECOVER_ACTION = "recover";
    // 참고 등급으로 내려가 대기 중 확인할 일을 시스템이 닫은 동작 이름
    public static final String DOWNGRADE_TO_NOTICE_ACTION = "downgrade-to-notice";
    // 근거 키: 서울 날짜마다 이상 판정 횟수를 더함 (예: day:2026-11-29)
    private static final String EVIDENCE_KEY_PREFIX = "day:";

    private final HealthIncidentRepository healthIncidentRepository;
    private final ReviewItemRecorder reviewItemRecorder;
    private final ReviewItemRepository reviewItemRepository;
    private final ReviewActionLogRepository reviewActionLogRepository;

    /**
     * 감시 항목 1종 반영: 이상 결과 > 열기·갱신 (+ 검토 큐 근거), 결과가 이상이 아닌 진행 중 기록 > 회복 판정
     * notificationCooldown: 회복 기록의 알림 시각을 물려받는 범위
     */
    @Transactional
    public void apply(HealthMonitor monitor, List<HealthCheckResult> results, Instant now, Duration notificationCooldown) {
        Map<String, HealthIncident> activeIncidentByTarget = healthIncidentRepository.findByResolvedAtIsNullOrderByLastSeenAtDesc()
                .stream()
                .filter(incident -> incident.getMonitorCode().equals(monitor.monitorCode()))
                .collect(Collectors.toMap(HealthIncident::getTargetKey, Function.identity(), (first, second) -> first));
        Map<String, HealthCheckResult> abnormalResultByTarget = results.stream()
                .filter(HealthCheckResult::isAbnormal)
                .collect(Collectors.toMap(HealthCheckResult::targetKey, Function.identity(), (first, second) -> first));

        // 이상 (새 감지 / 계속)
        abnormalResultByTarget.values().forEach(result -> {
            HealthIncident incident = activeIncidentByTarget.get(result.targetKey());
            if (incident == null) {
                incident = openIncident(monitor, result, now, notificationCooldown);
            } else {
                boolean isEscalated = incident.getSeverity() == HealthSeverity.WARNING
                        && result.severity() == HealthSeverity.CRITICAL;
                incident.refresh(result.targetLabel(), result.severity(), result.summary(), result.evidence(), now);
                if (isEscalated) {
                    incident.requestAlertOnEscalation(now, notificationCooldown);
                }
            }
            // 알림 대상 여부 (감시 항목·판정 둘 다 알림 대상일 때만)
            incident.changeOperatorAlertTarget(monitor.isOperatorAlertTarget() && result.isOperatorAlertTarget());
            // 참고 등급은 확인할 일을 만들지 않음 (이미 있던 대기 건은 닫음)
            if (result.severity() == HealthSeverity.NOTICE) {
                closePendingReviewItem(incident, DOWNGRADE_TO_NOTICE_ACTION, "downgraded to notice", now);
            } else {
                recordReviewSignal(monitor, incident, now);
            }
        });

        // 정상 (회복 유지 시간이 지난 것만)
        activeIncidentByTarget.values().stream()
                .filter(incident -> !abnormalResultByTarget.containsKey(incident.getTargetKey()))
                .filter(incident -> !now.isBefore(incident.getLastSeenAt().plus(RECOVERY_HOLD)))
                .forEach(incident -> resolveIncident(incident, now));
    }

    /** 검토 큐 대상 키: 감지 기록 1건 = 대상 1개 (회복 뒤 다시 생기면 새 대상, 120자 이내) */
    public static String toReviewTargetKey(HealthIncident incident) {
        return TextTruncation.truncateKeepingSurrogatePairs(
                "incident-" + incident.getId() + ":" + incident.getMonitorCode() + ":" + incident.getTargetKey(),
                ReviewItem.MAXIMUM_TARGET_KEY_LENGTH);
    }

    private HealthIncident openIncident(HealthMonitor monitor, HealthCheckResult result, Instant now, Duration notificationCooldown) {
        String monitorCode = monitor.monitorCode();
        Optional<HealthIncident> previousIncident = healthIncidentRepository
                .findTopByMonitorCodeAndTargetKeyAndResolvedAtIsNotNullOrderByResolvedAtDesc(monitorCode, result.targetKey());
        Instant inheritedLastNotifiedAt = previousIncident
                .map(HealthIncident::getLastNotifiedAt)
                .filter(lastNotifiedAt -> monitor.isRenotificationBlocked(lastNotifiedAt, now, notificationCooldown))
                .orElse(null);
        HealthIncident openedIncident = HealthIncident.open(monitorCode, result.targetKey(), result.targetLabel(),
                result.severity(), result.summary(), result.evidence(), now, inheritedLastNotifiedAt);
        previousIncident.ifPresent(previous -> openedIncident.inheritCriticalNotifiedAt(previous.getCriticalNotifiedAt()));
        HealthIncident incident = healthIncidentRepository.saveAndFlush(openedIncident);
        log.info("[health check] detected : monitor={}, target={}, severity={}", monitorCode, result.targetKey(),
                result.severity());
        return incident;
    }

    // 근거 1건 (그날 이상 판정 +1, 예시 = 지금 요약) > 처음이면 대상 연결
    private void recordReviewSignal(HealthMonitor monitor, HealthIncident incident, Instant now) {
        long reviewItemId = reviewItemRecorder.record(new ReviewSignal(HealthReviewKindHandler.KIND_CODE,
                toReviewTargetKey(incident), incident.getTargetLabel() + " · " + monitor.monitorLabel(), monitor.monitorCode(),
                ReviewEvidence.ofCount(EVIDENCE_KEY_PREFIX + SeoulCalendar.toSeoulDate(now), incident.getSummary(), 1)));
        if (incident.getReviewItemId() == null) {
            incident.linkReviewItem(reviewItemId);
        }
    }

    // 회복 > 아직 대기 중인 검토 대상은 시스템이 처리 (확인할 일이 사라짐, 처리 기록 남김)
    private void resolveIncident(HealthIncident incident, Instant now) {
        incident.resolve(now);
        log.info("[health check] resolved : monitor={}, target={}", incident.getMonitorCode(), incident.getTargetKey());
        closePendingReviewItem(incident, RECOVER_ACTION, "recovered", now);
    }

    // 대기 중인 검토 대상을 시스템이 처리 (처리 기록 남김, 이미 처리·무시된 건은 그대로)
    private void closePendingReviewItem(HealthIncident incident, String action, String logNote, Instant now) {
        if (incident.getReviewItemId() == null) {
            return;
        }
        reviewItemRepository.findByIdForUpdate(incident.getReviewItemId())
                .filter(ReviewItem::isPending)
                .ifPresent(reviewItem -> {
                    reviewItem.resolve(action, null, ReviewActionLog.SYSTEM_ACTOR, now);
                    reviewActionLogRepository.save(ReviewActionLog.create(reviewItem.getId(), reviewItem.getKindCode(),
                            action, ReviewActionLog.SYSTEM_ACTOR, null, logNote, now));
                });
    }
}
