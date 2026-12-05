package kr.suhsaechan.secbrief.application.admin.retention;

import java.time.LocalDate;

/**
 * 코호트 표 1행: 첫 실행 주(월요일 시작), 첫날 연 기기 수, D1·D7·D30 다시 연 비율 % (아직 그날이 안 온 주는 null)
 */
public record AdminCohortRow(LocalDate cohortWeekStart, long firstDayDeviceCount, Integer day1Percent,
                             Integer day7Percent, Integer day30Percent) {
}
