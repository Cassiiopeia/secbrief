package kr.suhsaechan.secbrief.application.search;

/**
 * 검색어 집계 칸 1개에 쌓인 수: 보이는 표기, 검색 수, 결과 0건 수, 바로 다시 검색 수
 */
public record SearchQueryDayCount(String displayQuery, long searchCount, long zeroResultCount, long refinedCount) {

    /** 실패 신호 수 (0건 + 바로 다시 검색): 검토 큐 근거 횟수 */
    public long failureCount() {
        return zeroResultCount + refinedCount;
    }

    public boolean isEmpty() {
        return searchCount == 0 && zeroResultCount == 0 && refinedCount == 0;
    }
}
