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
 * 새 글 폭증·중복 의심 (SOURCE_SURGE), 판정 2개: 최근 6시간 새 글 >= 최소 건수 이고 기대 건수 x 배수 이상,
 * 최근 6시간 수집 글 중 같은 출처 30일 안 이전 글과 제목이 같은 글이 5건 이상 · 절반 이상 (중복 판정 실패)
 * 기준선 학습 중이거나 첫 수집 24시간 안이면 폭증은 보지 않음 (첫 수집은 원래 많음)
 */
@Component
public class SourceSurgeMonitor extends SourceHealthMonitor {

    public static final String MONITOR_CODE = "SOURCE_SURGE";
    private static final Duration FIRST_COLLECT_GRACE = Duration.ofHours(24);
    // 제목 중복 판정: 최소 건수, 최소 비율
    private static final int MINIMUM_DUPLICATE_TITLE_COUNT = 5;
    private static final double MINIMUM_DUPLICATE_TITLE_RATIO = 0.5;

    private final SystemConfigService systemConfigService;

    public SourceSurgeMonitor(SourceHealthSnapshotLoader sourceHealthSnapshotLoader, SystemConfigService systemConfigService) {
        super(sourceHealthSnapshotLoader);
        this.systemConfigService = systemConfigService;
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "새 글 폭증·중복 의심";
    }

    // 평소 흐름과 견주는 판정이라 화면 표시만 (#293)
    @Override
    public boolean isOperatorAlertTarget() {
        return false;
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_SURGE_MULTIPLIER;
    }

    @Override
    protected HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now) {
        return judgeSurge(snapshot, threshold.doubleValue(), systemConfigService.getInt(ConfigKey.HEALTH_SURGE_MINIMUM_COUNT), now);
    }

    /** 판정: 제목 중복 > 새 글 폭증 (학습 중·첫 수집 직후 제외) */
    static HealthCheckResult judgeSurge(SourceHealthSnapshot snapshot, double multiplier, int minimumNewCount, Instant now) {
        int newCount = snapshot.statistics().newCountLastSixHours();
        double expectedCount = snapshot.baseline().expectedCount(now.minus(SourceHealthSnapshotLoader.RECENT_WINDOW), now);
        int collectedCount = snapshot.collectedCountLastSixHours();
        int duplicateTitleCount = snapshot.duplicateTitleCountLastSixHours();
        String evidence = "최근 6시간 새 글 " + newCount + "건 · 기대 " + SourceHealthText.toCountText(expectedCount) + "건 · 기준 "
                + SourceHealthText.toCountText(multiplier) + "배, 최소 " + minimumNewCount + "건 · 제목 같은 글 "
                + duplicateTitleCount + " / " + collectedCount + "건";

        boolean isDuplicateSuspected = duplicateTitleCount >= MINIMUM_DUPLICATE_TITLE_COUNT
                && duplicateTitleCount >= collectedCount * MINIMUM_DUPLICATE_TITLE_RATIO;
        if (isDuplicateSuspected) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "최근 6시간 글 " + collectedCount + "건 중 " + duplicateTitleCount + "건이 이전 글과 제목이 같아요. 중복 판정이 어긋났을 수 있어요.",
                    evidence);
        }
        boolean isSurgeCheckable = !snapshot.baseline().isLearning() && !snapshot.isCollectedForShorterThan(FIRST_COLLECT_GRACE, now);
        if (isSurgeCheckable && newCount >= minimumNewCount && newCount >= expectedCount * multiplier) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "최근 6시간 새 글이 " + newCount + "건으로 평소(" + SourceHealthText.toCountText(expectedCount) + "건)보다 크게 많아요.",
                    evidence);
        }
        return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(),
                isSurgeCheckable ? "새 글 수가 평소 범위예요." : "기준선을 배우는 중이라 폭증은 아직 보지 않아요.", evidence);
    }
}
