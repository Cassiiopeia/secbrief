package kr.suhsaechan.secbrief.application.health.source;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 수집 안 돎 (SOURCE_NOT_RUNNING): 켜진 출처의 마지막으로 끝난 수집이 기준 시간(주기 3배보다 짧으면 주기 3배)보다 오래됐거나 없음
 * 키가 없어 건너뛰는 출처처럼 기록 자체가 없으면 실패·멈춤 감시에 안 잡히는 것을 메움 (#443)
 */
@Component
public class SourceNotRunningMonitor extends SourceHealthMonitor {

    public static final String MONITOR_CODE = "SOURCE_NOT_RUNNING";
    // 주기 몇 번을 연달아 놓쳐야 안 도는 것으로 볼지
    private static final int MISSED_INTERVAL_COUNT = 3;
    // 설정이 빠진 출처는 고치기 전까지 계속 이상이라 알림은 하루 1번까지
    private static final Duration MINIMUM_RENOTIFICATION_INTERVAL = Duration.ofDays(1);

    public SourceNotRunningMonitor(SourceHealthSnapshotLoader sourceHealthSnapshotLoader) {
        super(sourceHealthSnapshotLoader);
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "수집 안 돎";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_NOT_RUNNING_HOURS;
    }

    @Override
    public boolean isRenotificationBlocked(Instant lastNotifiedAt, Instant now, Duration cooldown) {
        Duration interval = cooldown.compareTo(MINIMUM_RENOTIFICATION_INTERVAL) > 0 ? cooldown : MINIMUM_RENOTIFICATION_INTERVAL;
        return now.isBefore(lastNotifiedAt.plus(interval));
    }

    @Override
    protected HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now) {
        return judgeRunning(snapshot, Duration.ofHours(threshold.longValue()), now);
    }

    /** 판정: 끝난 수집 없음 > 마지막 수집이 너무 오래됨 */
    static HealthCheckResult judgeRunning(SourceHealthSnapshot snapshot, Duration minimumDuration, Instant now) {
        Duration missedDuration = snapshot.collectInterval().multipliedBy(MISSED_INTERVAL_COUNT);
        Duration allowedDuration = missedDuration.compareTo(minimumDuration) > 0 ? missedDuration : minimumDuration;
        Optional<Instant> lastFinishedAt = snapshot.recentRuns().stream()
                .map(SourceCollectRunSample::finishedAt)
                .findFirst();
        String evidence = "마지막 수집 " + lastFinishedAt.map(SourceHealthText::toSeoulTimeText).orElse("최근 2주 없음")
                + " · 기준 " + SourceHealthText.toDurationText(allowedDuration);

        if (lastFinishedAt.isEmpty()) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "켜져 있는데 최근 2주 동안 수집한 적이 없어요. 키 같은 수집 설정을 확인하거나 출처를 꺼 주세요.", evidence);
        }
        if (lastFinishedAt.get().plus(allowedDuration).isBefore(now)) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "수집이 정해진 주기대로 돌지 않아요.", evidence);
        }
        return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(), "주기대로 수집하고 있어요.", evidence);
    }
}
