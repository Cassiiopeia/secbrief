package kr.suhsaechan.secbrief.application.admin.retention;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 날짜별 건수 1행 (서울 날짜) + 기간 최댓값 대비 % (막대 길이)
 */
public record AdminDailyCountRow(LocalDate date, long count, int percentOfMaximum) {

    private static final int PERCENT = 100;

    /** 날짜·건수 짝 > 행 목록 (막대 길이: 기간 최댓값 대비 %) */
    public static List<AdminDailyCountRow> fromCounts(List<LocalDate> dates, List<Long> counts) {
        long maximumCount = counts.stream().mapToLong(Long::longValue).max().orElse(0);
        List<AdminDailyCountRow> dailyRows = new ArrayList<>();
        for (int index = 0; index < dates.size(); index++) {
            long count = counts.get(index);
            dailyRows.add(new AdminDailyCountRow(dates.get(index), count,
                    maximumCount == 0 ? 0 : (int) Math.round(count * (double) PERCENT / maximumCount)));
        }
        return dailyRows;
    }
}
