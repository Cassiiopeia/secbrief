package kr.suhsaechan.secbrief.application.admin.classification;

/**
 * 분류 현황 숫자: 전체·뉴스·뉴스 일반 주제, 이름 있는데 제품 미연결, 분류 대기, 대기 후보·추천 후보
 */
public record AdminClassificationSummary(long totalCount, long newsCount, long newsGeneralTopicCount,
                                         long subjectWithoutProductCount, long unclassifiedCount,
                                         long pendingProposalCount, long highlightedProposalCount) {

    /** 뉴스 중 일반 주제 비율 (%, 소수 첫째 자리, 뉴스 0건이면 0) */
    public double newsGeneralTopicPercent() {
        return newsCount == 0 ? 0 : Math.round(newsGeneralTopicCount * 1000.0 / newsCount) / 10.0;
    }
}
