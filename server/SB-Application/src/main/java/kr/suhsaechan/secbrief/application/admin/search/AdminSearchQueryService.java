package kr.suhsaechan.secbrief.application.admin.search;

import java.sql.Date;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 검색어 현황 조회 (#166, 읽기만, search_query_daily): 기간 숫자(검색·0건·바로 다시 검색), 인기 검색어, 실패 많은 검색어
 * 기간 2개: 7일, 30일 (오늘 포함, 서울 날짜), 그 밖은 7일
 */
@Service
@RequiredArgsConstructor
public class AdminSearchQueryService {

    public static final List<Integer> PERIOD_DAYS = List.of(7, 30);
    // 표마다 행 수
    static final int ROW_LIMIT = 20;

    private static final String SUMMARY_SQL = """
            select coalesce(sum(search_count), 0) as search_count, coalesce(sum(zero_result_count), 0) as zero_result_count,
                   coalesce(sum(refined_count), 0) as refined_count
              from search_query_daily where search_date >= :sinceDate
            """;
    // 기간 합: 표기는 가장 최근 날짜 값
    private static final String ROWS_SQL = """
            select (array_agg(display_query order by search_date desc))[1] as display_query,
                   sum(search_count) as search_count, sum(zero_result_count) as zero_result_count,
                   sum(refined_count) as refined_count
              from search_query_daily
             where search_date >= :sinceDate
             group by query_key
            having %s
             order by %s, query_key
             limit :limit
            """;
    private static final String POPULAR_FILTER = "sum(search_count) > 0";
    private static final String POPULAR_ORDER = "sum(search_count) desc";
    private static final String FAILING_FILTER = "sum(zero_result_count) + sum(refined_count) > 0";
    private static final String FAILING_ORDER = "sum(zero_result_count) + sum(refined_count) desc, sum(search_count) desc";

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final Clock clock;

    /** 기간 값 > 허용 기간 (모르는 값이면 7일) */
    public static int toPeriodDays(Integer days) {
        return days != null && PERIOD_DAYS.contains(days) ? days : PERIOD_DAYS.get(0);
    }

    public AdminSearchQuerySummary loadSummary(int days) {
        return namedParameterJdbcTemplate.queryForObject(SUMMARY_SQL, Map.of("sinceDate", toSinceDate(days)),
                (resultSet, rowNumber) -> new AdminSearchQuerySummary(days, resultSet.getLong("search_count"),
                        resultSet.getLong("zero_result_count"), resultSet.getLong("refined_count")));
    }

    /** 인기 검색어 (검색 많은 순) */
    public List<AdminSearchQueryRow> loadPopularRows(int days) {
        return loadRows(days, POPULAR_FILTER, POPULAR_ORDER);
    }

    /** 실패 많은 검색어 (0건 + 바로 다시 검색 많은 순) */
    public List<AdminSearchQueryRow> loadFailingRows(int days) {
        return loadRows(days, FAILING_FILTER, FAILING_ORDER);
    }

    private List<AdminSearchQueryRow> loadRows(int days, String havingClause, String orderClause) {
        return namedParameterJdbcTemplate.query(ROWS_SQL.formatted(havingClause, orderClause),
                Map.of("sinceDate", toSinceDate(days), "limit", ROW_LIMIT),
                (resultSet, rowNumber) -> new AdminSearchQueryRow(resultSet.getString("display_query"),
                        resultSet.getLong("search_count"), resultSet.getLong("zero_result_count"),
                        resultSet.getLong("refined_count")));
    }

    // 오늘 포함 days 일 (서울 날짜)
    private Date toSinceDate(int days) {
        LocalDate today = SeoulCalendar.toSeoulDate(clock.instant());
        return Date.valueOf(today.minusDays(days - 1L));
    }
}
