package kr.suhsaechan.secbrief.application.health;

import java.time.Clock;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.operation.health.HealthAlert;
import kr.suhsaechan.secbrief.operation.health.HealthAlertRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 감지 항목 처리기 (관리자 동작): 확인(알림 멈춤), 무시(기간) > 관리자 기록
 * 판정(HealthCheckRunner)과 분리: 공통 검토 큐(#168)로 옮길 때 이 처리기만 바꿈
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HealthAlertHandler {

    private final HealthAlertRepository healthAlertRepository;
    private final AdminAuditService adminAuditService;
    private final Clock clock;

    @Transactional
    public HealthAlert acknowledge(long alertId, String adminUsername) {
        HealthAlert alert = findActiveAlert(alertId);
        alert.acknowledge(adminUsername, clock.instant());
        adminAuditService.record(adminUsername, AdminAuditAction.HEALTH_ALERT_ACKNOWLEDGE, toAuditTarget(alert),
                alert.getSummary());
        log.info("[health alert] acknowledged : id={}, monitor={}, target={}", alertId, alert.getMonitorCode(),
                alert.getTargetKey());
        return alert;
    }

    @Transactional
    public HealthAlert ignore(long alertId, HealthMuteDuration muteDuration, String adminUsername) {
        HealthAlert alert = findActiveAlert(alertId);
        Instant now = clock.instant();
        alert.ignore(adminUsername, now, now.plus(muteDuration.getDuration()));
        adminAuditService.record(adminUsername, AdminAuditAction.HEALTH_ALERT_IGNORE, toAuditTarget(alert),
                "mute=" + muteDuration.name() + ", " + alert.getSummary());
        log.info("[health alert] ignored : id={}, monitor={}, target={}, mute={}", alertId, alert.getMonitorCode(),
                alert.getTargetKey(), muteDuration);
        return alert;
    }

    private HealthAlert findActiveAlert(long alertId) {
        HealthAlert alert = healthAlertRepository.findById(alertId)
                .orElseThrow(() -> new CustomException(ErrorCode.HEALTH_ALERT_NOT_FOUND));
        if (!alert.isActive()) {
            throw new CustomException(ErrorCode.HEALTH_ALERT_ALREADY_RESOLVED);
        }
        return alert;
    }

    private static String toAuditTarget(HealthAlert alert) {
        return alert.getMonitorCode() + ":" + alert.getTargetKey();
    }
}
