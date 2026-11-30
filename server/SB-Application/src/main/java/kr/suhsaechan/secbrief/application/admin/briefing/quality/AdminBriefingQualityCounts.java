package kr.suhsaechan.secbrief.application.admin.briefing.quality;

/**
 * 품질 점검 숫자 4개: 저장된 브리핑 수, 그중 점검한 수, 지금 브리핑이 의심인 수(마지막 점검 기준), 숨긴 브리핑 수
 */
public record AdminBriefingQualityCounts(long briefCount, long checkedCount, long suspiciousCount, long hiddenCount) {

    public long uncheckedCount() {
        return Math.max(0, briefCount - checkedCount);
    }

    /** 점검한 브리핑 중 의심 비율 (%, 소수 첫째 자리) */
    public double suspiciousPercent() {
        return AdminBriefingQualityPercent.of(suspiciousCount, checkedCount);
    }
}
