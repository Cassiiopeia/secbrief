package kr.suhsaechan.secbrief.application.admin.health;

import java.time.LocalDate;

/**
 * 출처 상태 그래프·표 1일 (서울 날짜): 새 글, 평소 기대 건수(소수 1자리), 수집 실패, 받은 항목, 못 읽은 항목
 */
public record AdminSourceHealthDayRow(LocalDate collectDate, int newCount, double expectedCount, int failureCount,
                                      int fetchedCount, int rejectedCount) {
}
