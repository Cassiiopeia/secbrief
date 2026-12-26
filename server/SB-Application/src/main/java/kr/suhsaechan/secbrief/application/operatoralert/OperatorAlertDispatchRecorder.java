package kr.suhsaechan.secbrief.application.operatoralert;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.application.health.HealthMonitorRegistry;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatch;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatchRepository;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthIncidentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자 알림 기록 트랜잭션 묶음: 보낼 기록 읽기(새 감지·지속, 회복), 한 시간 보낸 수, 보낸 기록 + 감지 기록 알림 시각 반영
 * 보낼 기록 = 진행 중 + 검토 큐 대상이 대기(확인·무시 안 함) + 알릴 때가 됨 (OperatorAlertSchedule). 발송(외부 호출)은 트랜잭션 밖
 */
@Component
@RequiredArgsConstructor
public class OperatorAlertDispatchRecorder {

    private static final Duration HOURLY_LIMIT_WINDOW = Duration.ofHours(1);

    private final HealthMonitorRegistry healthMonitorRegistry;
    private final HealthIncidentRepository healthIncidentRepository;
    private final ReviewItemRepository reviewItemRepository;
    private final OperatorAlertDispatchRepository operatorAlertDispatchRepository;

    @Transactional(readOnly = true)
    public List<HealthIncident> findDueIncidents(Instant now) {
        List<HealthIncident> scheduledIncidents = healthIncidentRepository.findByResolvedAtIsNullOrderByLastSeenAtDesc().stream()
                .filter(incident -> OperatorAlertSchedule.isAlertDue(incident, healthMonitorRegistry.isNightAlertTarget(
                        incident.getMonitorCode(), incident.getTargetLabel()), now))
                .toList();
        Set<Long> pendingReviewItemIds = reviewItemRepository.findAllById(scheduledIncidents.stream()
                        .map(HealthIncident::getReviewItemId).filter(Objects::nonNull).toList()).stream()
                .filter(ReviewItem::isPending)
                .map(ReviewItem::getId)
                .collect(Collectors.toSet());
        return Stream.concat(scheduledIncidents.stream()
                        .filter(incident -> pendingReviewItemIds.contains(incident.getReviewItemId())),
                findHeldAndRecovered(now).stream()).toList();
    }

    // 밤이라 미룬 사이 스스로 회복한 이상 (검토 대상은 회복 때 닫혀 대기 여부를 보지 않음)
    private List<HealthIncident> findHeldAndRecovered(Instant now) {
        if (!OperatorAlertSchedule.isDaytime(now)) {
            return List.of();
        }
        return healthIncidentRepository.findByResolvedAtIsNotNullAndLastNotifiedAtIsNullAndFirstSeenAtBetween(
                OperatorAlertSchedule.toLastNightStart(now), OperatorAlertSchedule.toDigestTime(now));
    }

    /** 아직 해소되지 않은 알림 대상 이상 건수 (묶음 대기·확인한 항목 포함) */
    @Transactional(readOnly = true)
    public int countOpenIncidents() {
        return (int) healthIncidentRepository.findByResolvedAtIsNullOrderByLastSeenAtDesc().stream()
                .filter(incident -> incident.isOperatorAlertTarget()
                        && healthMonitorRegistry.isOperatorAlertTarget(incident.getMonitorCode()))
                .count();
    }

    /** 회복 알림 대기 (알린 적 있고 회복 알림 전) */
    @Transactional(readOnly = true)
    public List<HealthIncident> findRecoveredIncidents() {
        return healthIncidentRepository.findByResolvedAtIsNotNullAndNotifiedCountGreaterThanAndRecoveryNotifiedAtIsNull(0);
    }

    /** 발송 기록 없이 회복 알림 완료만 표시 (조용한 회복) */
    @Transactional
    public void markRecoveryNotified(Collection<Long> incidentIds, Instant notifiedAt) {
        healthIncidentRepository.findAllById(incidentIds).forEach(incident -> incident.markRecoveryNotified(notifiedAt));
    }

    @Transactional(readOnly = true)
    public long countDispatchesInLastHour(Instant now) {
        return operatorAlertDispatchRepository.countBySentAtAfterAndIsTestFalse(now.minus(HOURLY_LIMIT_WINDOW));
    }

    @Transactional(readOnly = true)
    public List<OperatorAlertDispatch> findRecentDispatches(int limit) {
        return operatorAlertDispatchRepository.findAllByOrderBySentAtDesc(Limit.of(limit));
    }

    /**
     * 보낸 기록 저장 > 전달했으면(또는 받는 기기 없음) 감지 기록 알림 시각 반영 (전달 실패면 다음 판정 때 다시)
     */
    @Transactional
    public void recordDispatch(Instant sentAt, OperatorAlertMessage message, OperatorAlertDeliveryResult deliveryResult,
                               Collection<Long> notifiedIncidentIds, Collection<Long> recoveredIncidentIds, boolean isTest) {
        operatorAlertDispatchRepository.save(OperatorAlertDispatch.record(sentAt, message.title(), message.body(),
                message.alertCount(), deliveryResult.successCount(), deliveryResult.failureCount(), isTest));
        if (deliveryResult.isUndelivered()) {
            return;
        }
        healthIncidentRepository.findAllById(notifiedIncidentIds).forEach(incident -> {
            incident.markNotified(sentAt);
            // 이미 회복한 것을 담아 보냈으면 회복 알림은 따로 보내지 않음
            if (!incident.isActive()) {
                incident.markRecoveryNotified(sentAt);
            }
        });
        healthIncidentRepository.findAllById(recoveredIncidentIds).forEach(incident -> incident.markRecoveryNotified(sentAt));
    }
}
