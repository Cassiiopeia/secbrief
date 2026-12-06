package kr.suhsaechan.secbrief.application.admin.follow;

/**
 * 기간별 건수 표 1행: 표시 이름, 오늘·최근 7일·최근 30일 건수 (서울 날짜, 오늘 포함)
 * 필드 이름은 usageCountTable 조각과 같음 (같은 표 조각으로 그림)
 */
public record AdminPeriodCountRow(String label, long todayCount, long recent7DaysCount, long recent30DaysCount) {
}
