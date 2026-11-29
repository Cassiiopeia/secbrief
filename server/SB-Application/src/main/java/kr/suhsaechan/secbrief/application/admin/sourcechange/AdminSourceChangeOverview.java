package kr.suhsaechan.secbrief.application.admin.sourcechange;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 원문 변경 화면 (#153): 숫자 6개(7일 바뀐 기사, 다시 요약 대기, 7일 다시 쓴 브리핑, 철회, 마지막 NVD 성공, EPSS 기준일),
 * 확인할 일(마지막 추적 실패 에러 코드, 오래 성공 없음), 종류별 건수, 실행 기록, 최근 변경
 */
public record AdminSourceChangeOverview(
        long changedArticleCountLast7Days,
        long refreshPendingCount,
        long briefRewrittenCountLast7Days,
        int refreshDailyLimit,
        long withdrawnCount,
        Instant lastNvdSuccessAt,
        LocalDate latestEpssScoredOn,
        String lastNvdFailureErrorCode,
        boolean isNvdTrackingStale,
        List<AdminSourceChangeKindRow> kindRows,
        List<AdminSourceChangeCheckRow> checkRows,
        List<AdminSourceChangeRow> changeRows
) {

    /** 확인할 일이 있는지 (마지막 NVD 추적 실패, 오래 성공 없음) */
    public boolean hasAttention() {
        return lastNvdFailureErrorCode != null || isNvdTrackingStale;
    }
}
