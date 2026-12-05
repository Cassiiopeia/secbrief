package kr.suhsaechan.secbrief.application.health.server;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorSummaryRow;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;

/**
 * 서버 오류 건수 감시 공통: 최근 60분 합계 >= 기준 > 이상, 근거는 많이 난 순 3개
 */
abstract class ServerErrorCountMonitor implements HealthMonitor {

    private static final Duration CHECK_WINDOW = Duration.ofMinutes(60);
    private static final int EVIDENCE_ROW_COUNT = 3;
    private static final String TARGET_ADMIN_PATH = "/admin/health";

    private final ServerErrorBucketRepository serverErrorBucketRepository;

    ServerErrorCountMonitor(ServerErrorBucketRepository serverErrorBucketRepository) {
        this.serverErrorBucketRepository = serverErrorBucketRepository;
    }

    abstract ServerErrorKind errorKind();

    abstract String targetKey();

    /** 알림 요약에 쓰는 대상 이름 */
    abstract String targetLabel();

    abstract HealthSeverity severity();

    @Override
    public String findTargetAdminPath(String targetKey) {
        return TARGET_ADMIN_PATH;
    }

    @Override
    public List<HealthCheckResult> check(HealthCheckContext context) {
        if (!context.isEnabledFor(targetKey())) {
            return List.of();
        }
        long errorCount = serverErrorBucketRepository.sumSince(errorKind(), context.now().minus(CHECK_WINDOW));
        BigDecimal threshold = context.thresholdOf(targetKey());
        String summary = "최근 60분 " + targetLabel() + "가 " + errorCount + "건이에요.";
        if (BigDecimal.valueOf(errorCount).compareTo(threshold) < 0) {
            return List.of(HealthCheckResult.normal(targetKey(), targetLabel(), summary, ""));
        }
        return List.of(HealthCheckResult.abnormal(targetKey(), targetLabel(), severity(), summary, toEvidence(context)));
    }

    private String toEvidence(HealthCheckContext context) {
        return serverErrorBucketRepository.findTopSince(context.now().minus(CHECK_WINDOW), Integer.MAX_VALUE).stream()
                .filter(row -> row.kind() == errorKind())
                .limit(EVIDENCE_ROW_COUNT)
                .map(ServerErrorCountMonitor::toEvidenceLine)
                .collect(Collectors.joining(" / "));
    }

    private static String toEvidenceLine(ServerErrorSummaryRow row) {
        return row.origin() + " " + row.summary() + " " + row.errorCount() + "건";
    }
}
