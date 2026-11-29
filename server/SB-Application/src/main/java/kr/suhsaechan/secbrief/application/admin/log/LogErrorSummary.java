package kr.suhsaechan.secbrief.application.admin.log;

import java.util.List;

/**
 * 오류 묶음 요약: 건수 많은 순 묶음, 묶음 상한을 넘어 셈만 한 건수, 훑은 줄 수·상한 도달, 기간을 줄였는지
 */
public record LogErrorSummary(List<LogErrorGroup> groups, long totalEntryCount, long ungroupedEntryCount,
                              long scannedLineCount, boolean isScanLimitReached, boolean isRangeClamped) {
}
