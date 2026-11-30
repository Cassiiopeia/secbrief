package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import java.util.List;

/**
 * 출처별 의심률 1행 (최근 4주 점검 기록): 출처, 점검 수, 의심 수, 사실 값만 대조한 수, 주별 의심률(오래된 주 > 이번 주, 점검 없는 주는 null)
 */
public record AdminBriefingQualitySourceRow(String sourceCode, String displayName, long checkCount, long suspiciousCount,
                                            long factsOnlyCount, List<Double> weeklySuspiciousPercents) {

    public double suspiciousPercent() {
        return AdminBriefingQualityPercent.of(suspiciousCount, checkCount);
    }
}
