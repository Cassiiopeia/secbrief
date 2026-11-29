package kr.suhsaechan.secbrief.application.admin.log;

import java.time.Instant;
import java.util.List;

/**
 * 로그 조회 1쪽: 최신순 항목, 더 이전 항목 유무(다음 조회 기간 끝 = oldestTimestamp), 훑은 줄 수·상한 도달, 기간을 줄였는지
 */
public record LogSearchResult(List<LogFileEntry> entries, boolean hasOlderEntries, Instant oldestTimestamp,
                              long scannedLineCount, boolean isScanLimitReached, boolean isRangeClamped) {
}
