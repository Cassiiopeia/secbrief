package kr.suhsaechan.secbrief.application.health.source;

/**
 * 출처 1곳 수집 집계: 최근 24시간 시도·실패, 최근 14일 시도·실패, 14일 본문 받은 성공·그중 받은 항목 0개, 최근 6시간 새 글
 * 실패는 SourceCollectRunSample.isCountedFailure 와 같은 기준 (형식 오류·배포 중단 제외)
 */
public record SourceRunStatistics(int attemptCountLastDay, int failureCountLastDay, int attemptCountTwoWeeks,
                                  int failureCountTwoWeeks, int fetchedRunCountTwoWeeks, int emptyFetchRunCountTwoWeeks,
                                  int newCountLastSixHours) {

    public static final SourceRunStatistics EMPTY = new SourceRunStatistics(0, 0, 0, 0, 0, 0, 0);

    /** 14일 기준 실패율 (시도가 없으면 0) */
    public double failureRateTwoWeeks() {
        return attemptCountTwoWeeks == 0 ? 0 : (double) failureCountTwoWeeks / attemptCountTwoWeeks;
    }

    public double failureRateLastDay() {
        return attemptCountLastDay == 0 ? 0 : (double) failureCountLastDay / attemptCountLastDay;
    }
}
