package kr.suhsaechan.secbrief.application.health.source;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;

/**
 * 출처 감시 공통 틀: 켜진 출처 재료 읽기(판정 1회 공용) > 감시를 끈 출처 빼기 > 출처마다 판정 (대상 키 = source.code)
 */
public abstract class SourceHealthMonitor implements HealthMonitor {

    private final SourceHealthSnapshotLoader sourceHealthSnapshotLoader;

    protected SourceHealthMonitor(SourceHealthSnapshotLoader sourceHealthSnapshotLoader) {
        this.sourceHealthSnapshotLoader = sourceHealthSnapshotLoader;
    }

    @Override
    public final List<HealthCheckResult> check(HealthCheckContext context) {
        List<SourceHealthSnapshot> snapshots = context.tickCache().computeIfAbsent(SourceHealthSnapshotLoader.TICK_CACHE_KEY,
                () -> sourceHealthSnapshotLoader.loadEnabledSources(context.now()));
        return snapshots.stream()
                .filter(snapshot -> context.isEnabledFor(snapshot.sourceCode()))
                .map(snapshot -> judge(snapshot, context.thresholdOf(snapshot.sourceCode()), context.now()))
                .toList();
    }

    @Override
    public final String findTargetAdminPath(String targetKey) {
        return toSourceHealthPath(targetKey);
    }

    /** 출처 상태 화면 경로 단일 지점: /admin/sources/{source.code}/health */
    public static String toSourceHealthPath(String sourceCode) {
        return "/admin/sources/" + sourceCode + "/health";
    }

    /** 출처 1곳 판정 (정상이어도 화면 미리 보기용 요약·근거를 채움) */
    protected abstract HealthCheckResult judge(SourceHealthSnapshot snapshot, BigDecimal threshold, Instant now);
}
