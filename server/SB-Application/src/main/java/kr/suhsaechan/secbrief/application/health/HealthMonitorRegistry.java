package kr.suhsaechan.secbrief.application.health;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * 감시 항목 목록 단일 지점: 등록된 HealthMonitor 빈 전체 (code 순), code > 감시 항목
 */
@Component
public class HealthMonitorRegistry {

    private final List<HealthMonitor> monitors;

    public HealthMonitorRegistry(List<HealthMonitor> monitors) {
        this.monitors = monitors.stream().sorted(Comparator.comparing(HealthMonitor::monitorCode)).toList();
    }

    public List<HealthMonitor> findAll() {
        return monitors;
    }

    public Optional<HealthMonitor> find(String monitorCode) {
        return monitors.stream().filter(monitor -> monitor.monitorCode().equals(monitorCode)).findFirst();
    }

    /** 대상 상세 화면 경로 (모르는 code·경로 없는 감시는 null) */
    public String findTargetAdminPath(String monitorCode, String targetKey) {
        return find(monitorCode).map(monitor -> monitor.findTargetAdminPath(targetKey)).orElse(null);
    }

    /** 운영자 알림 대상 감시인지 (모르는 code 는 대상) */
    public boolean isOperatorAlertTarget(String monitorCode) {
        return find(monitorCode).map(HealthMonitor::isOperatorAlertTarget).orElse(true);
    }

    /** 회복을 모든 채널로 알리는 감시인지 (false = 관제소처럼 기록하는 채널에만, 모르는 code 는 true) */
    public boolean isRecoveryAlertTarget(String monitorCode) {
        return find(monitorCode).map(HealthMonitor::isRecoveryAlertTarget).orElse(true);
    }

    /** 직전 알림 때문에 다시 알리지 않을 때인지 (처음 알림은 false, 모르는 code 는 재알림 간격) */
    public boolean isRenotificationBlocked(String monitorCode, Instant lastNotifiedAt, Instant now, Duration cooldown) {
        if (lastNotifiedAt == null) {
            return false;
        }
        return find(monitorCode)
                .map(monitor -> monitor.isRenotificationBlocked(lastNotifiedAt, now, cooldown))
                .orElseGet(() -> now.isBefore(lastNotifiedAt.plus(cooldown)));
    }

    /** 화면 이름 (모르는 code 는 code 그대로: 다른 버전이 남긴 항목) */
    public String labelOf(String monitorCode) {
        return find(monitorCode).map(HealthMonitor::monitorLabel).orElse(monitorCode);
    }
}
