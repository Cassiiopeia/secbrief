package kr.suhsaechan.secbrief.application.admin.sourcechange;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheck;

/**
 * 추적 실행 기록 1줄: 종류 이름, 상태(정상·실패·진행 중·중단됨), 범위, 건수, 에러 코드, 시각
 * 1시간 넘게 끝나지 않은 기록은 중단됨 (서버가 도중에 다시 시작)
 */
public record AdminSourceChangeCheckRow(String kindLabel, String statusLabel, String statusTone, Instant windowStart,
                                        Instant windowEnd, int readCount, int changedArticleCount, int createdArticleCount,
                                        int withdrawnCount, int refreshRequestedCount, int refreshSkippedCount,
                                        String errorCode, Instant startedAt) {

    static AdminSourceChangeCheckRow from(SourceChangeCheck check, boolean isInterrupted) {
        return new AdminSourceChangeCheckRow(AdminSourceChangeLabels.ofCheckKind(check.getCheckKind()),
                AdminSourceChangeLabels.ofCheckStatus(check.getStatus(), isInterrupted),
                AdminSourceChangeLabels.toneOfCheckStatus(check.getStatus(), isInterrupted),
                check.getWindowStart(), check.getWindowEnd(), check.getReadCount(), check.getChangedArticleCount(),
                check.getCreatedArticleCount(), check.getWithdrawnCount(), check.getRefreshRequestedCount(),
                check.getRefreshSkippedCount(), check.getErrorCode(), check.getStartedAt());
    }
}
