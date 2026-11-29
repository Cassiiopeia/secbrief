package kr.suhsaechan.secbrief.application.health;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.operation.health.HealthAlert;
import kr.suhsaechan.secbrief.operation.health.HealthAlertRepository;
import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 판정 결과 > 감지 항목 상태 반영 (감시 항목 1종씩): 새 감지 열기 · 계속 이상 갱신 · 무시 기간 끝나면 다시 대기 · 정상이 이어지면 회복
 * 회복 후 쿨다운 안에 다시 감지되면 이전 알림 시각을 물려받음 (깜빡임에 바로 다시 알리지 않게)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class HealthAlertLifecycle {

    // 정상 판정이 이만큼 이어지면 회복 (판정 틱 10분 2번: 한 번 성공 뒤 다시 실패하는 깜빡임 거름)
    static final Duration RECOVERY_HOLD = Duration.ofMinutes(20);
    private static final EnumSet<HealthAlertStatus> ACTIVE_STATUSES =
            EnumSet.of(HealthAlertStatus.PENDING, HealthAlertStatus.ACKNOWLEDGED, HealthAlertStatus.IGNORED);

    private final HealthAlertRepository healthAlertRepository;

    /**
     * 감시 항목 1종 반영: 이상 결과 > 열기·갱신, 결과가 이상이 아닌 활성 항목 > 회복 판정
     * notificationCooldown: 회복 기록의 알림 시각을 물려받는 범위
     */
    @Transactional
    public void apply(String monitorCode, List<HealthCheckResult> results, Instant now, Duration notificationCooldown) {
        Map<String, HealthAlert> activeAlertByTarget = healthAlertRepository.findByStatusIn(ACTIVE_STATUSES).stream()
                .filter(alert -> alert.getMonitorCode().equals(monitorCode))
                .collect(Collectors.toMap(HealthAlert::getTargetKey, Function.identity()));
        Map<String, HealthCheckResult> abnormalResultByTarget = results.stream()
                .filter(HealthCheckResult::isAbnormal)
                .collect(Collectors.toMap(HealthCheckResult::targetKey, Function.identity(), (first, second) -> first));

        // 이상 (새 감지 / 계속 / 무시 기간 끝)
        abnormalResultByTarget.values().forEach(result -> {
            HealthAlert activeAlert = activeAlertByTarget.get(result.targetKey());
            if (activeAlert == null) {
                openAlert(monitorCode, result, now, notificationCooldown);
                return;
            }
            if (activeAlert.isMuteExpired(now)) {
                activeAlert.reopenAfterMute();
                log.info("[health check] reopened after mute : monitor={}, target={}", monitorCode, result.targetKey());
            }
            activeAlert.refresh(result.targetLabel(), result.severity(), result.summary(), result.evidence(), now);
        });

        // 정상 (회복 유지 시간이 지난 것만)
        activeAlertByTarget.values().stream()
                .filter(alert -> !abnormalResultByTarget.containsKey(alert.getTargetKey()))
                .filter(alert -> !now.isBefore(alert.getLastSeenAt().plus(RECOVERY_HOLD)))
                .forEach(alert -> {
                    alert.resolve(now);
                    log.info("[health check] resolved : monitor={}, target={}", monitorCode, alert.getTargetKey());
                });
    }

    private void openAlert(String monitorCode, HealthCheckResult result, Instant now, Duration notificationCooldown) {
        Instant inheritedLastNotifiedAt = healthAlertRepository
                .findTopByMonitorCodeAndTargetKeyAndStatusOrderByResolvedAtDesc(monitorCode, result.targetKey(),
                        HealthAlertStatus.RESOLVED)
                .map(HealthAlert::getLastNotifiedAt)
                .filter(lastNotifiedAt -> now.isBefore(lastNotifiedAt.plus(notificationCooldown)))
                .orElse(null);
        healthAlertRepository.save(HealthAlert.open(monitorCode, result.targetKey(), result.targetLabel(),
                result.severity(), result.summary(), result.evidence(), now, inheritedLastNotifiedAt));
        log.info("[health check] detected : monitor={}, target={}, severity={}", monitorCode, result.targetKey(),
                result.severity());
    }
}
