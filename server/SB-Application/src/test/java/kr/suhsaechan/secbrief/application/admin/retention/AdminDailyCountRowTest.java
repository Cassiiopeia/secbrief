package kr.suhsaechan.secbrief.application.admin.retention;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 날짜별 건수 행: 막대 길이는 기간 최댓값 대비 %, 전부 0이면 0%
 */
class AdminDailyCountRowTest {

    @Test
    void calculatesPercentAgainstMaximum() {
        List<AdminDailyCountRow> rows = AdminDailyCountRow.fromCounts(
                List.of(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)), List.of(3L, 12L));

        assertThat(rows).extracting(AdminDailyCountRow::percentOfMaximum).containsExactly(25, 100);
    }

    @Test
    void returnsZeroPercentWhenAllCountsAreZero() {
        List<AdminDailyCountRow> rows = AdminDailyCountRow.fromCounts(List.of(LocalDate.of(2026, 12, 1)), List.of(0L));

        assertThat(rows.get(0).percentOfMaximum()).isZero();
        assertThat(AdminDailyCountRow.fromCounts(List.of(), List.of())).isEmpty();
    }
}
