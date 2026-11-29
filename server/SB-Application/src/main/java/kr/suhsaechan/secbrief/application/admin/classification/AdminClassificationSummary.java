package kr.suhsaechan.secbrief.application.admin.classification;

/**
 * 분류 현황 숫자: 전체·뉴스·뉴스 일반 주제, 분야를 붙이는 기사·분야 못 정함(그 밖), 이름 있는데 제품 미연결, 분류 대기, 대기 후보·추천 후보
 */
public record AdminClassificationSummary(long totalCount, long newsCount, long newsGeneralTopicCount,
                                         long fieldClassifiedCount, long unknownFieldCount,
                                         long subjectWithoutProductCount, long unclassifiedCount,
                                         long pendingProposalCount, long highlightedProposalCount) {

    /** 뉴스 중 일반 주제 비율 (%, 소수 첫째 자리, 뉴스 0건이면 0) */
    public double newsGeneralTopicPercent() {
        return toPercent(newsGeneralTopicCount, newsCount);
    }

    /** 분야를 붙이는 기사 중 분야 못 정함 비율 (%) */
    public double unknownFieldPercent() {
        return toPercent(unknownFieldCount, fieldClassifiedCount);
    }

    private static double toPercent(long partCount, long wholeCount) {
        return wholeCount == 0 ? 0 : Math.round(partCount * 1000.0 / wholeCount) / 10.0;
    }
}
