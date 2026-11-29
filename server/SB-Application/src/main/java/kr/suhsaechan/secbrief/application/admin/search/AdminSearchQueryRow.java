package kr.suhsaechan.secbrief.application.admin.search;

/**
 * 검색어 1행 (기간 합): 보이는 표기, 검색 수, 결과 0건 수, 바로 다시 검색 수
 */
public record AdminSearchQueryRow(String displayQuery, long searchCount, long zeroResultCount, long refinedCount) {

    /** 실패율 (%): 0건 + 바로 다시 검색 / 검색 수 (100 넘으면 100) */
    public long failurePercent() {
        return Math.min(100, AdminSearchQuerySummary.toPercent(zeroResultCount + refinedCount, searchCount));
    }
}
