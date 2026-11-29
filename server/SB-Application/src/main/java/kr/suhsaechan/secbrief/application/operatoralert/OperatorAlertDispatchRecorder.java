package kr.suhsaechan.secbrief.application.operatoralert;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatch;
import kr.suhsaechan.secbrief.operation.alert.OperatorAlertDispatchRepository;
import kr.suhsaechan.secbrief.operation.health.HealthAlert;
import kr.suhsaechan.secbrief.operation.health.HealthAlertRepository;
import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 운영자 알림 기록 트랜잭션 묶음: 보낼 항목 읽기(새 감지·재알림, 회복), 한 시간 보낸 수, 보낸 기록 + 항목 알림 시각 반영
 * 발송(외부 호출)은 트랜잭션 밖에서 함
 */
@Component
@RequiredArgsConstructor
public class OperatorAlertDispatchRecorder {

    private static final Duration HOURLY_LIMIT_WINDOW = Duration.ofHours(1);

    private final HealthAlertRepository healthAlertRepository;
    private final OperatorAlertDispatchRepository operatorAlertDispatchRepository;

    /** 보낼 때가 된 처리 대기 항목 (아직 안 보냄 또는 쿨다운 지남) */
    @Transactional(readOnly = true)
    public List<HealthAlert> findDueAlerts(Instant now, Duration cooldown) {
        return healthAlertRepository.findByStatusIn(EnumSet.of(HealthAlertStatus.PENDING)).stream()
                .filter(alert -> alert.isNotificationDue(now, cooldown))
                .toList();
    }

    /** 회복 알림 대기 (알린 적 있고 회복 알림 전) */
    @Transactional(readOnly = true)
    public List<HealthAlert> findRecoveredAlerts() {
        return healthAlertRepository.findByStatusAndNotifiedCountGreaterThanAndRecoveryNotifiedAtIsNull(
                HealthAlertStatus.RESOLVED, 0);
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
     * 보낸 기록 저장 > 전달했으면(또는 받는 기기 없음) 항목 알림 시각 반영 (전달 실패면 다음 판정 때 다시)
     */
    @Transactional
    public void recordDispatch(Instant sentAt, OperatorAlertMessage message, OperatorAlertDeliveryResult deliveryResult,
                               Collection<Long> notifiedAlertIds, Collection<Long> recoveredAlertIds, boolean isTest) {
        operatorAlertDispatchRepository.save(OperatorAlertDispatch.record(sentAt, message.title(), message.body(),
                message.alertCount(), deliveryResult.successCount(), deliveryResult.failureCount(), isTest));
        if (deliveryResult.isUndelivered()) {
            return;
        }
        healthAlertRepository.findAllById(notifiedAlertIds).forEach(alert -> alert.markNotified(sentAt));
        healthAlertRepository.findAllById(recoveredAlertIds).forEach(alert -> alert.markRecoveryNotified(sentAt));
    }
}
