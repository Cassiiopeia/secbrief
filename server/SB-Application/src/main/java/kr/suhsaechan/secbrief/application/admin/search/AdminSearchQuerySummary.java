package kr.suhsaechan.secbrief.application.admin.search;

/**
 * 기간 검색 숫자: 기간(일), 검색 수, 결과 0건 수, 바로 다시 검색 수
 */
public record AdminSearchQuerySummary(int days, long searchCount, long zeroResultCount, long refinedCount) {

    /** 결과 0건 비율 (%, 검색이 없으면 0) */
    public long zeroResultPercent() {
        return toPercent(zeroResultCount, searchCount);
    }

    /** 바로 다시 검색 비율 (%, 검색이 없으면 0) */
    public long refinedPercent() {
        return toPercent(refinedCount, searchCount);
    }

    static long toPercent(long part, long total) {
        return total == 0 ? 0 : Math.round(part * 100.0 / total);
    }
}
