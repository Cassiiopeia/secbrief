package kr.suhsaechan.secbrief.application.health.source;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 수집 실패 반복 (SOURCE_COLLECT_FAILING): 배포 중단을 뺀 실패(응답 오류·시간 초과·형식 읽기 실패)가 연속 N회 > 알림 (2N 이상 심각)
 * 또는 24시간 시도 6회 이상에서 실패율 >= max(50%, 14일 기준 실패율 + 30%p) (드문드문 실패, 형식 오류 제외, 화면 표시만 #293)
 */
@Component
public class SourceCollectFailingMonitor extends SourceHealthMonitor {

    public static final String MONITOR_CODE = "SOURCE_COLLECT_FAILING";
    // 실패율 판정 최소 시도 수 (24시간), 최소 실패율, 기준 실패율에 더하는 폭
    private static final int MINIMUM_ATTEMPT_COUNT_FOR_RATE = 6;
    private static final double MINIMUM_FAILURE_RATE = 0.5;
    private static final double FAILURE_RATE_MARGIN = 0.3;
    private static final int CRITICAL_THRESHOLD_MULTIPLE = 2;

    public SourceCollectFailingMonitor(SourceHealthSnapshotLoader sourceHealthSnapshotLoader) {
        super(sourceHealthSnapshotLoader);
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "수집 실패 반복";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_FAILURE_CONSECUTIVE_COUNT;
    }

    @Override
    protected HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now) {
        return judgeFailures(snapshot, threshold.intValue());
    }

    /** 판정: 연속 실패 수 > 24시간 실패율 > 요약 (마지막 응답 코드나 원인) */
    static HealthCheckResult judgeFailures(SourceHealthSnapshot snapshot, int consecutiveThreshold) {
        int consecutiveFailureCount = countConsecutiveFailures(snapshot.recentRuns());
        SourceRunStatistics statistics = snapshot.statistics();
        double alarmFailureRate = Math.max(MINIMUM_FAILURE_RATE, statistics.failureRateTwoWeeks() + FAILURE_RATE_MARGIN);
        String lastCause = findLastFailureCause(snapshot.recentRuns()).orElse("없음");
        String evidence = "연속 실패 " + consecutiveFailureCount + "회 · 기준 " + consecutiveThreshold + "회 · 24시간 실패 "
                + statistics.failureCountLastDay() + " / " + statistics.attemptCountLastDay() + "회 · 14일 실패율 "
                + SourceHealthText.toPercentText(statistics.failureRateTwoWeeks()) + " · 마지막 원인 " + lastCause;

        if (consecutiveFailureCount >= consecutiveThreshold) {
            HealthSeverity severity = consecutiveFailureCount >= consecutiveThreshold * CRITICAL_THRESHOLD_MULTIPLE
                    ? HealthSeverity.CRITICAL : HealthSeverity.WARNING;
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), severity,
                    "수집이 " + consecutiveFailureCount + "회 연속 실패했어요 (" + lastCause + ").", evidence);
        }
        boolean isFailureRateHigh = statistics.attemptCountLastDay() >= MINIMUM_ATTEMPT_COUNT_FOR_RATE
                && statistics.failureRateLastDay() >= alarmFailureRate;
        if (isFailureRateHigh) {
            return HealthCheckResult.abnormalWithoutAlert(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "24시간 동안 수집 " + statistics.attemptCountLastDay() + "회 중 " + statistics.failureCountLastDay()
                            + "회 실패했어요 (" + lastCause + ").", evidence);
        }
        return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(),
                consecutiveFailureCount == 0 ? "최근 수집이 성공했어요." : "최근 " + consecutiveFailureCount + "회 실패했지만 기준보다 적어요.",
                evidence);
    }

    // 최신부터 성공 전까지 센 실패 (배포 중단은 건너뜀)
    static int countConsecutiveFailures(List<SourceCollectRunSample> recentRuns) {
        int failureCount = 0;
        for (SourceCollectRunSample run : recentRuns) {
            if (run.isSuccess()) {
                break;
            }
            if (!run.isInterrupted()) {
                failureCount++;
            }
        }
        return failureCount;
    }

    // 마지막 실패의 원인 글: 형식 오류 > "형식 읽기 실패", 응답 코드 > "응답 403", 그 외 "연결 실패·시간 초과"
    private static Optional<String> findLastFailureCause(List<SourceCollectRunSample> recentRuns) {
        return recentRuns.stream()
                .filter(run -> !run.isSuccess() && !run.isInterrupted())
                .findFirst()
                .map(SourceCollectFailingMonitor::toFailureCause);
    }

    private static String toFailureCause(SourceCollectRunSample run) {
        if (run.isFormatError()) {
            return "형식 읽기 실패";
        }
        return run.httpStatus() != null ? "응답 " + run.httpStatus() : "연결 실패·시간 초과";
    }
}
