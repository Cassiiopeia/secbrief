package kr.suhsaechan.secbrief.application.admin.story;

/**
 * 묶음 현황 숫자: 묶음 수, 묶인 기사 수, 뉴스(30일) 건수·같은 사건 중복 건수(묶음마다 대표 1건 빼고), 대기 후보,
 * 자동으로 묶인 기사 수(지금) · 자동으로 묶였다가 나눈 기사 수
 */
public record AdminStorySummary(long storyCount, long groupedArticleCount, long recentNewsCount, long recentNewsDuplicateCount,
                                long pendingProposalCount, long autoJoinedArticleCount, long autoJoinedSplitArticleCount) {

    /** 뉴스 같은 사건 중복 비율 (%, 소수 첫째 자리) */
    public double recentNewsDuplicatePercent() {
        return toPercent(recentNewsDuplicateCount, recentNewsCount);
    }

    /** 자동 묶음 정확도 (%): 나누지 않고 남은 자동 기사 / (남은 + 나눈), 자동 기사 없으면 null */
    public Double autoAccuracyPercent() {
        long autoTotalCount = autoJoinedArticleCount + autoJoinedSplitArticleCount;
        return autoTotalCount == 0 ? null : toPercent(autoJoinedArticleCount, autoTotalCount);
    }

    private static double toPercent(long count, long totalCount) {
        return totalCount == 0 ? 0 : Math.round(count * 1000.0 / totalCount) / 10.0;
    }
}
