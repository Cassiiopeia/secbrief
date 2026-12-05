package kr.suhsaechan.secbrief.application.health.source;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 출처 멈춤 (SOURCE_STALLED): 새 글 없는 시간 >= max(최소 시간, 주기 x 3) 이고 그동안 기대 건수 >= 기준 > 이상 (기준 2배 이상이면 심각)
 * 기준선 학습 중이거나 드문 출처도 최대 대기 시간을 넘으면 이상 (0 이면 끔)
 */
@Component
public class SourceStalledMonitor extends SourceHealthMonitor {

    public static final String MONITOR_CODE = "SOURCE_STALLED";
    // 조용한 시간의 최소 배수 (수집 주기 x 3: 수집이 한두 번 비어도 멈춤으로 보지 않게)
    private static final int MINIMUM_QUIET_INTERVAL_MULTIPLE = 3;
    private static final int CRITICAL_THRESHOLD_MULTIPLE = 2;

    private final SystemConfigService systemConfigService;

    public SourceStalledMonitor(SourceHealthSnapshotLoader sourceHealthSnapshotLoader,
                                SystemConfigService systemConfigService) {
        super(sourceHealthSnapshotLoader);
        this.systemConfigService = systemConfigService;
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "출처 멈춤";
    }

    // 평소 흐름과 견주는 판정이라 화면 표시만 (#293)
    @Override
    public boolean isOperatorAlertTarget() {
        return false;
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_STALL_EXPECTED_COUNT;
    }

    @Override
    protected HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now) {
        return judgeStall(snapshot, threshold.doubleValue(),
                Duration.ofHours(systemConfigService.getInt(ConfigKey.HEALTH_STALL_MINIMUM_HOURS)),
                Duration.ofHours(systemConfigService.getInt(ConfigKey.HEALTH_STALL_MAXIMUM_HOURS)), now);
    }

    /**
     * 판정: 마지막 활동 없음 > 판정 안 함, 조용한 시간·기대 건수 계산 > 최대 대기 넘음 / 기대 건수 기준 이상
     * maximumQuietDuration: 0 이면 최대 대기 기준을 쓰지 않음
     */
    static HealthCheckResult judgeStall(SourceHealthSnapshot snapshot, double expectedCountThreshold,
                                        Duration minimumQuietDuration, Duration maximumQuietDuration, Instant now) {
        if (snapshot.lastActivityAt() == null) {
            return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(), "아직 받은 새 글이 없어 판정을 쉬어요.", "");
        }
        Duration quietDuration = Duration.between(snapshot.lastActivityAt(), now);
        Duration requiredQuietDuration = longerOf(minimumQuietDuration,
                snapshot.collectInterval().multipliedBy(MINIMUM_QUIET_INTERVAL_MULTIPLE));
        double expectedCount = snapshot.baseline().expectedCount(snapshot.lastActivityAt(), now);
        String evidence = "기대 " + SourceHealthText.toCountText(expectedCount) + "건 · 새 글 없는 시간 "
                + SourceHealthText.toDurationText(quietDuration) + " · 기준 " + SourceHealthText.toCountText(expectedCountThreshold)
                + "건 · 마지막 새 글 " + SourceHealthText.toSeoulTimeText(snapshot.lastActivityAt())
                + (snapshot.baseline().isLearning() ? " · 기준선 학습 중" : "");

        boolean isOverMaximumQuiet = !maximumQuietDuration.isZero() && quietDuration.compareTo(maximumQuietDuration) >= 0;
        boolean isExpectedCountMissed = !snapshot.baseline().isLearning()
                && quietDuration.compareTo(requiredQuietDuration) >= 0 && expectedCount >= expectedCountThreshold;
        if (isExpectedCountMissed) {
            HealthSeverity severity = expectedCount >= expectedCountThreshold * CRITICAL_THRESHOLD_MULTIPLE
                    ? HealthSeverity.CRITICAL : HealthSeverity.WARNING;
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), severity,
                    "평소라면 새 글이 " + SourceHealthText.toCountText(expectedCount) + "건쯤 왔을 시간인데 "
                            + SourceHealthText.toDurationText(quietDuration) + "째 새 글이 없어요.", evidence);
        }
        if (isOverMaximumQuiet) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    SourceHealthText.toDurationText(quietDuration) + "째 새 글이 없어요. 최대 대기 시간을 넘었어요.", evidence);
        }
        return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(),
                SourceHealthText.toDurationText(quietDuration) + " 전에 새 글을 받았어요.", evidence);
    }

    private static Duration longerOf(Duration left, Duration right) {
        return left.compareTo(right) >= 0 ? left : right;
    }
}
