package kr.suhsaechan.secbrief.application.admin.retention;

import java.time.LocalDate;

/**
 * 날짜별 건수 1행 (서울 날짜) + 기간 최댓값 대비 % (막대 길이)
 */
public record AdminDailyCountRow(LocalDate date, long count, int percentOfMaximum) {
}
