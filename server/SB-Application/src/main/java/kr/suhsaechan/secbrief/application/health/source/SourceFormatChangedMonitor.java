package kr.suhsaechan.secbrief.application.health.source;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 형식 변경 의심 (SOURCE_FORMAT_CHANGED), 판정 3개: 형식 오류 2회 연속(심각),
 * 본문 받은 최근 3회의 못 읽은 항목 비율 >= 기준, 최근 3회 받은 항목 0개인데 14일 기록 10회 이상에서 0개가 없었음
 */
@Component
public class SourceFormatChangedMonitor extends SourceHealthMonitor {

    public static final String MONITOR_CODE = "SOURCE_FORMAT_CHANGED";
    // 연속 형식 오류 기준, 비율을 보는 최근 성공 수, 0개 이력 판정 최소 기록 수
    private static final int CONSECUTIVE_FORMAT_ERROR_THRESHOLD = 2;
    private static final int RECENT_FETCH_RUN_COUNT = 3;
    private static final int MINIMUM_HISTORY_RUN_COUNT = 10;
    private static final double PERCENT = 100;

    public SourceFormatChangedMonitor(SourceHealthSnapshotLoader sourceHealthSnapshotLoader) {
        super(sourceHealthSnapshotLoader);
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "형식 변경 의심";
    }

    // 평소 흐름과 견주는 판정이라 화면 표시만 (#293)
    @Override
    public boolean isOperatorAlertTarget() {
        return false;
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_FORMAT_REJECT_PERCENT;
    }

    @Override
    protected HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now) {
        return judgeFormat(snapshot, threshold.doubleValue() / PERCENT);
    }

    /** 판정: 연속 형식 오류 > 못 읽은 비율 > 받은 항목 0개 이어짐 */
    static HealthCheckResult judgeFormat(SourceHealthSnapshot snapshot, double rejectRatioThreshold) {
        int consecutiveFormatErrorCount = countConsecutiveFormatErrors(snapshot.recentRuns());
        List<SourceCollectRunSample> recentFetchRuns = snapshot.recentRuns().stream()
                .filter(SourceCollectRunSample::hasFetchedItems)
                .limit(RECENT_FETCH_RUN_COUNT)
                .toList();
        int fetchedCount = recentFetchRuns.stream().mapToInt(SourceCollectRunSample::fetchedCount).sum();
        int rejectedCount = recentFetchRuns.stream().mapToInt(SourceCollectRunSample::rejectedCount).sum();
        double rejectRatio = fetchedCount == 0 ? 0 : (double) rejectedCount / fetchedCount;
        String evidence = "연속 형식 오류 " + consecutiveFormatErrorCount + "회 · 최근 " + recentFetchRuns.size()
                + "회 받은 항목 " + fetchedCount + "개 중 못 읽음 " + rejectedCount + "개 (" + SourceHealthText.toPercentText(rejectRatio)
                + ") · 기준 " + SourceHealthText.toPercentText(rejectRatioThreshold);

        if (consecutiveFormatErrorCount >= CONSECUTIVE_FORMAT_ERROR_THRESHOLD) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.CRITICAL,
                    "피드 형식을 " + consecutiveFormatErrorCount + "회 연속 읽지 못했어요. 출처 형식이 바뀌었을 수 있어요.", evidence);
        }
        boolean hasEnoughRecentRuns = recentFetchRuns.size() == RECENT_FETCH_RUN_COUNT;
        if (hasEnoughRecentRuns && fetchedCount > 0 && rejectRatio >= rejectRatioThreshold) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "받은 항목의 " + SourceHealthText.toPercentText(rejectRatio) + "에서 제목·링크·날짜를 읽지 못했어요.", evidence);
        }
        if (hasEnoughRecentRuns && fetchedCount == 0 && isEmptyFetchUnusual(snapshot.statistics())) {
            return HealthCheckResult.abnormal(snapshot.sourceCode(), snapshot.displayName(), HealthSeverity.WARNING,
                    "평소엔 항목이 늘 있었는데 최근 " + RECENT_FETCH_RUN_COUNT + "회 받은 항목이 0개예요.", evidence);
        }
        return HealthCheckResult.normal(snapshot.sourceCode(), snapshot.displayName(),
                recentFetchRuns.isEmpty() ? "항목 수를 기록한 수집이 아직 없어요." : "받은 항목을 잘 읽고 있어요.", evidence);
    }

    // 최근 3회를 뺀 14일 기록이 10회 이상이고 그중 0개였던 적이 없음 (원래 0개가 흔한 출처는 데이터가 거름)
    private static boolean isEmptyFetchUnusual(SourceRunStatistics statistics) {
        int historyRunCount = statistics.fetchedRunCountTwoWeeks() - RECENT_FETCH_RUN_COUNT;
        int historyEmptyRunCount = statistics.emptyFetchRunCountTwoWeeks() - RECENT_FETCH_RUN_COUNT;
        return historyRunCount >= MINIMUM_HISTORY_RUN_COUNT && historyEmptyRunCount <= 0;
    }

    // 최신부터 센 형식 오류 (배포 중단은 건너뜀, 성공·다른 실패에서 멈춤)
    static int countConsecutiveFormatErrors(List<SourceCollectRunSample> recentRuns) {
        int formatErrorCount = 0;
        for (SourceCollectRunSample run : recentRuns) {
            if (run.isInterrupted()) {
                continue;
            }
            if (!run.isFormatError()) {
                break;
            }
            formatErrorCount++;
        }
        return formatErrorCount;
    }
}
