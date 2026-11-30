package kr.suhsaechan.secbrief.application.health.source;

import java.time.LocalDate;

/**
 * 출처 1곳 하루 수집 집계 (서울 날짜): 새 글(기사 수집 시각 기준), 실패 수, 받은 항목, 못 읽은 항목
 */
public record SourceDailyCollectCount(LocalDate collectDate, int newCount, int failureCount, int fetchedCount,
                                      int rejectedCount) {

    public static SourceDailyCollectCount empty(LocalDate collectDate) {
        return new SourceDailyCollectCount(collectDate, 0, 0, 0, 0);
    }
}
