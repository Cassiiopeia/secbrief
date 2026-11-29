package kr.suhsaechan.secbrief.application.admin.interest;

/**
 * 분야를 정한 근거별 기사 수 (최근 30일, ClassificationSource): 제품 사전, 분야 낱말, AI, 못 정함 + 분류 대기(전체 기간)
 */
public record AdminClassificationSourceCounts(long productCount, long keywordCount, long aiCount, long noneCount,
                                              long unclassifiedCount) {

    public long classifiedCount() {
        return productCount + keywordCount + aiCount + noneCount;
    }
}
