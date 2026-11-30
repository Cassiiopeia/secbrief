package kr.suhsaechan.secbrief.common.review.query;

/**
 * 종류 1개 현황: 종류 값(이름·설명·근거 이름·단위·추천 기준·무시 기한·켜짐) + 대기·추천 수 + 화면 주소
 */
public record ReviewKindSummary(String code, String name, String shortName, String description, String evidenceLabel,
                                String evidenceUnit, int recommendEvidenceCount, Integer ignoreDays, boolean isEnabled,
                                String adminPath, long pendingCount, long recommendedCount) {

    public boolean hasRecommended() {
        return recommendedCount > 0;
    }
}
