package kr.suhsaechan.secbrief.application.admin.briefing;

import java.util.List;

/**
 * AI 브리핑 화면 묶음: 상태별 수, 고쳐 쓰기 비율, 대응 모아보기 연결률, 설정, 출처별 표, 최근 실패
 */
public record AdminBriefingOverview(AdminBriefingStatusCounts statusCounts, AdminBriefingCallStats callStats,
                                    AdminResponseGuideCoverage responseGuideCoverage, AdminSummarySettings settings,
                                    List<AdminBriefingSourceRow> sourceRows, List<AdminBriefingFailureRow> failureRows) {
}
