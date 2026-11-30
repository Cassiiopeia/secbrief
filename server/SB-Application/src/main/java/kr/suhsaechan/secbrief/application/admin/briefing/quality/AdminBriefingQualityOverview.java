package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import java.util.List;
import kr.suhsaechan.secbrief.application.summary.quality.BriefQualityBatchProgress;

/**
 * 브리핑 품질 화면 값: 숫자 4개, 출처별 의심률, 사유별 수, 주 이름표(오래된 주부터), 일괄 점검(하루 상한·오늘 남은 수·도는 중·마지막 회차, 없으면 null),
 * 사실 값만 대조하는 출처 이름
 */
public record AdminBriefingQualityOverview(AdminBriefingQualityCounts counts, List<AdminBriefingQualitySourceRow> sourceRows,
                                           List<AdminBriefingQualityKindRow> kindRows, List<String> weekLabels,
                                           int dailyCheckLimit, int remainingCheckCount, boolean isBatchRunning,
                                           BriefQualityBatchProgress lastBatchProgress,
                                           AdminBriefingQualityFactsOnlySources factsOnlySources) {
}
