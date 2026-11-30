package kr.suhsaechan.secbrief.application.summary.quality;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefCheckScope;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefQualityReport;
import lombok.Getter;

/**
 * 일괄 점검 회차 1번의 진행 (화면 표시용): 시작·끝 시각, 대상 수, 점검 수, 의심 수, 사실 값만 대조한 수
 * 점검 스레드 1개가 쓰고 화면 요청이 읽음 (volatile)
 */
@Getter
public final class BriefQualityBatchProgress {

    private final Instant startedAt;
    private final int targetCount;
    private volatile Instant finishedAt;
    private volatile int checkedCount;
    private volatile int suspiciousCount;
    private volatile int factsOnlyCount;

    private BriefQualityBatchProgress(Instant startedAt, int targetCount) {
        this.startedAt = startedAt;
        this.targetCount = targetCount;
    }

    static BriefQualityBatchProgress started(Instant startedAt, int targetCount) {
        return new BriefQualityBatchProgress(startedAt, targetCount);
    }

    void add(BriefQualityReport report) {
        checkedCount++;
        if (report.isSuspicious()) {
            suspiciousCount++;
        }
        if (report.scope() == BriefCheckScope.FACTS_ONLY) {
            factsOnlyCount++;
        }
    }

    void finish(Instant finishedAt) {
        this.finishedAt = finishedAt;
    }

    public boolean isFinished() {
        return finishedAt != null;
    }
}
