package kr.suhsaechan.secbrief.application.admin.health;

/**
 * 요일별 기준선 1행: 요일 이름, 하루 평균 새 글 (소수 1자리)
 */
public record AdminSourceHealthWeekdayRow(String dayLabel, double dailyAverage) {
}
