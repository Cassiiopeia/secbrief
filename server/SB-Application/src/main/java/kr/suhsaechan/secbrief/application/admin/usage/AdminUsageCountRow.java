package kr.suhsaechan.secbrief.application.admin.usage;

/**
 * 일별 집계 표 1행: 묶음, 표시 이름, 오늘·최근 7일·최근 30일 건수 (서울 날짜, 오늘 포함)
 */
public record AdminUsageCountRow(ApiUsageGroup usageGroup, String label, long todayCount, long recent7DaysCount,
                                 long recent30DaysCount) {
}
