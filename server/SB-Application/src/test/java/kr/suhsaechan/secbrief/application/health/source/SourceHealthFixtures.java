package kr.suhsaechan.secbrief.application.health.source;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.CollectRun;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;

/**
 * 출처 감시 시험 재료: 고르게 게시하는 기준선, 수집 기록 1회, 재료 묶음
 */
final class SourceHealthFixtures {

    // 판정 시각: 2026-11-29(일) 15:00 서울
    static final Instant NOW = Instant.parse("2026-11-29T06:00:00Z");
    static final int HOURS_PER_DAY = 24;

    private SourceHealthFixtures() {
    }

    /** 하루 dailyCount 건을 요일·시간 고르게 (56일 + 첫 게시 60일 전) */
    static SourceCollectBaseline uniformBaseline(int dailyCount) {
        List<PublishedHourCount> hourCounts = new ArrayList<>();
        // 56일 = 요일마다 8일, 나머지는 앞 시간부터 1건씩
        int weekdayTotal = dailyCount * 8;
        for (int day = 1; day <= 7; day++) {
            for (int hour = 0; hour < HOURS_PER_DAY; hour++) {
                long hourCount = weekdayTotal / HOURS_PER_DAY + (hour < weekdayTotal % HOURS_PER_DAY ? 1 : 0);
                if (hourCount > 0) {
                    hourCounts.add(new PublishedHourCount(day, hour, hourCount));
                }
            }
        }
        return SourceCollectBaseline.calculate(hourCounts, NOW.minus(Duration.ofDays(60)), NOW);
    }

    /** 게시 기록이 3일뿐인 출처 (학습 중) */
    static SourceCollectBaseline learningBaseline() {
        return SourceCollectBaseline.calculate(List.of(new PublishedHourCount(5, 10, 30)), NOW.minus(Duration.ofDays(3)), NOW);
    }

    static SourceCollectRunSample success(int minutesAgo, int newCount, Integer fetchedCount, Integer rejectedCount) {
        Instant startedAt = NOW.minus(Duration.ofMinutes(minutesAgo));
        return new SourceCollectRunSample(startedAt, startedAt.plusSeconds(3), true, newCount, 0, fetchedCount,
                rejectedCount, 200, null);
    }

    static SourceCollectRunSample notModified(int minutesAgo) {
        Instant startedAt = NOW.minus(Duration.ofMinutes(minutesAgo));
        return new SourceCollectRunSample(startedAt, startedAt.plusSeconds(1), true, 0, 0, 0, 0, 304, null);
    }

    static SourceCollectRunSample failure(int minutesAgo, String errorCode, Integer httpStatus) {
        Instant startedAt = NOW.minus(Duration.ofMinutes(minutesAgo));
        return new SourceCollectRunSample(startedAt, startedAt.plusSeconds(10), false, 0, null, null, null, httpStatus,
                errorCode);
    }

    static SourceCollectRunSample apiFailure(int minutesAgo, Integer httpStatus) {
        return failure(minutesAgo, ErrorCode.EXTERNAL_API_ERROR.name(), httpStatus);
    }

    static SourceCollectRunSample formatFailure(int minutesAgo) {
        return failure(minutesAgo, ErrorCode.FEED_PARSE_ERROR.name(), null);
    }

    static SourceCollectRunSample interrupted(int minutesAgo) {
        return failure(minutesAgo, CollectRun.INTERRUPTED_ERROR_CODE, null);
    }

    static SourceHealthSnapshot snapshot(SourceCollectBaseline baseline, Instant lastActivityAt,
                                         List<SourceCollectRunSample> recentRuns, SourceRunStatistics statistics) {
        return snapshot(baseline, lastActivityAt, recentRuns, statistics, 0, 0);
    }

    static SourceHealthSnapshot snapshot(SourceCollectBaseline baseline, Instant lastActivityAt,
                                         List<SourceCollectRunSample> recentRuns, SourceRunStatistics statistics,
                                         int collectedCountLastSixHours, int duplicateTitleCountLastSixHours) {
        return new SourceHealthSnapshot("TEST_SOURCE", "시험 출처", 30, NOW.minus(Duration.ofDays(60)), lastActivityAt,
                baseline, recentRuns, statistics, collectedCountLastSixHours, duplicateTitleCountLastSixHours);
    }
}
