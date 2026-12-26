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
    protected HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now) {
        return judgeRunning(snapshot, Duration.ofHours(threshold.longValue()), now);
    }

    /** 판정: 늦었는데 설정이 빠짐 > 끝난 수집 없음 > 마지막 수집이 너무 오래됨 */
    static HealthCheckResult judgeRunning(SourceHealthSnapshot snapshot, Duration minimumDuration, Instant now) {
        Duration missedDuration = snapshot.collectInterval().multipliedBy(MISSED_INTERVAL_COUNT);
        Duration allowedDuration = missedDuration.compareTo(minimumDuration) > 0 ? missedDuration : minimumDuration;
        Optional<Instant> lastFinishedAt = snapshot.recentRuns().stream()
                .map(SourceCollectRunSample::finishedAt)
                .findFirst();
        String evidence = "마지막 수집 " + lastFinishedAt.map(SourceHealthText::toSeoulTimeText).orElse("최근 2주 없음")
                + " · 기준 " + SourceHealthText.toDurationText(allowedDuration);

        boolean isOverdue = lastFinishedAt.map(finishedAt -> finishedAt.plus(allowedDuration).isBefore(now)).orElse(true);
        // 키가 없어 일부러 건너뛰는 출처는 사람이 급히 할 일이 없어 화면 표시만
        if (isOverdue && snapshot.missingSetting() != null) {
            return HealthCheckResult.notice(snapshot.sourceCode(), snapshot.displayName(),
                    "설정 필요: " + snapshot.missingSetting(), evidence);
        }
        if (lastFinishedAt.isEmpty()) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "켜져 있는데 최근 2주 동안 수집한 적이 없어요. 키 같은 수집 설정을 확인하거나 출처를 꺼 주세요.", evidence);
        }
        if (isOverdue) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "수집이 정해진 주기대로 돌지 않아요.", evidence);
        }
        return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(), "주기대로 수집하고 있어요.", evidence);
    }
}
