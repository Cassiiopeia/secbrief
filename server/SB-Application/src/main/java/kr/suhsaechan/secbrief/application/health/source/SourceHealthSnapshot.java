package kr.suhsaechan.secbrief.application.health.source;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * 판정 1회의 출처 1곳 재료: 출처 code·이름·주기, 첫 수집·마지막 활동 시각, 기준선, 최근 수집(최신순), 집계, 최근 6시간 수집 글·제목 중복 글 수
 * lastActivityAt: 새 글이나 합친 글이 있던 마지막 시각 (없으면 null)
 * missingSetting: 수집을 건너뛰게 하는 빠진 설정 안내 (없으면 null)
 */
public record SourceHealthSnapshot(String sourceCode, String displayName, int intervalMinutes, Instant firstCollectedAt,
                                   Instant lastActivityAt, SourceCollectBaseline baseline,
                                   List<SourceCollectRunSample> recentRuns, SourceRunStatistics statistics,
                                   int collectedCountLastSixHours, int duplicateTitleCountLastSixHours,
                                   String missingSetting) {

    public SourceHealthSnapshot {
        recentRuns = List.copyOf(recentRuns);
    }

    public Duration collectInterval() {
        return Duration.ofMinutes(intervalMinutes);
    }

    /** 처음 수집한 지 이 기간이 안 됐는지 (첫 수집 폭증·기록 부족) */
    public boolean isCollectedForShorterThan(Duration duration, Instant now) {
        return firstCollectedAt == null || now.isBefore(firstCollectedAt.plus(duration));
    }
}
