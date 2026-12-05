package kr.suhsaechan.secbrief.application.admin.retention;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountRow;
import kr.suhsaechan.secbrief.application.admin.usage.AdminUsageCountService;
import kr.suhsaechan.secbrief.application.admin.usage.ApiUsageGroup;
import kr.suhsaechan.secbrief.member.constant.ClientPlatform;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 관리자 리텐션 화면 (#127): 숫자 카드, 주별 코호트(D1·D7·D30), 일 활성 기기 60일, 좋아요 많은 기사·일별 좋아요, 알림 누름률
 * 재료는 식별값 없는 건수 표만 (app_open_daily, article_like, api_usage_daily)
 */
@Service
@RequiredArgsConstructor
public class AdminRetentionService {

    // 코호트 12주, 일 활성 60일, 좋아요 기간 7일·일별 14일, 많은 기사 20개
    static final int COHORT_WEEK_COUNT = 12;
    static final int ACTIVE_DEVICE_DAYS = 60;
    static final int LIKE_RANKING_DAYS = 7;
    static final int DAILY_LIKE_DAYS = 14;
    static final int LIKED_ARTICLE_LIMIT = 20;
    private static final int PERCENT = 100;

    // 첫 실행 주마다: 첫날·N일 뒤에 연 기기 수 (platform 이 빈 글자면 전체)
    private static final String COHORT_SQL = """
            select date_trunc('week', first_opened_on)::date as cohort_week_start,
                   coalesce(sum(open_count) filter (where open_date = first_opened_on), 0) as day0_count,
                   coalesce(sum(open_count) filter (where open_date = first_opened_on + 1), 0) as day1_count,
                   coalesce(sum(open_count) filter (where open_date = first_opened_on + 7), 0) as day7_count,
                   coalesce(sum(open_count) filter (where open_date = first_opened_on + 30), 0) as day30_count
              from app_open_daily
             where first_opened_on >= :since and first_opened_on <= :until and (:platform = '' or platform = :platform)
             group by 1 order by 1 desc
            """;
    private static final String DAILY_ACTIVE_SQL = """
            select open_date, sum(open_count) as device_count from app_open_daily
             where open_date >= :since and (:platform = '' or platform = :platform)
             group by open_date order by open_date desc
            """;
    private static final String LIKED_ARTICLES_SQL = """
            select a.id, coalesce(nullif(a.translated_title, ''), a.title) as display_title,
                   count(*) filter (where l.created_at >= :since) as period_count, count(*) as total_count
              from article_like l join article a on a.id = l.article_id
             where l.article_id in (select article_id from article_like where created_at >= :since)
             group by a.id, display_title
             order by period_count desc, total_count desc, a.id desc
             limit :limit
            """;
    private static final String DAILY_LIKE_SQL = """
            select (created_at at time zone 'Asia/Seoul')::date as like_date, count(*) as like_count
              from article_like where created_at >= :since group by 1 order by 1 desc
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final AdminUsageCountService adminUsageCountService;
    private final Clock clock;

    /** 숫자 카드 (대시보드 카드와 같은 값) */
    public AdminRetentionSummary loadSummary() {
        LocalDate today = SeoulCalendar.toSeoulDate(clock.instant());
        LocalDate lastWeekStart = toWeekStart(today).minusWeeks(1);
        List<AdminCohortRow> lastWeekCohort = loadCohortRows(lastWeekStart, lastWeekStart.plusDays(6), null, today);
        AdminCohortRow lastWeekRow = lastWeekCohort.isEmpty() ? null : lastWeekCohort.get(0);
        Map<ApiUsageGroup, AdminUsageCountRow> usageByGroup = loadUsageByGroup(
                List.of(ApiUsageGroup.PUSH_ACCEPTED, ApiUsageGroup.NOTIFICATION_OPEN));
        return new AdminRetentionSummary(
                countActiveDevices(today.minusDays(1)),
                lastWeekRow == null ? 0 : lastWeekRow.firstDayDeviceCount(),
                lastWeekRow == null ? null : lastWeekRow.day1Percent(),
                countLikesSince(today.minusDays(LIKE_RANKING_DAYS - 1)),
                toPercent(usageByGroup.get(ApiUsageGroup.NOTIFICATION_OPEN).recent7DaysCount(),
                        usageByGroup.get(ApiUsageGroup.PUSH_ACCEPTED).recent7DaysCount()));
    }

    /** 최근 12주 코호트 (platform null 이면 전체) */
    public List<AdminCohortRow> loadCohortRows(ClientPlatform platform) {
        LocalDate today = SeoulCalendar.toSeoulDate(clock.instant());
        LocalDate since = toWeekStart(today).minusWeeks(COHORT_WEEK_COUNT - 1);
        return loadCohortRows(since, today, platform, today);
    }

    /** 최근 60일 일 활성 기기 (최신 먼저) */
    public List<AdminDailyCountRow> loadDailyActiveDevices(ClientPlatform platform) {
        LocalDate since = SeoulCalendar.toSeoulDate(clock.instant()).minusDays(ACTIVE_DEVICE_DAYS - 1);
        List<LocalDate> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        namedParameterJdbcTemplate.query(DAILY_ACTIVE_SQL, new MapSqlParameterSource()
                .addValue("since", since).addValue("platform", platform == null ? "" : platform.name()), resultSet -> {
            dates.add(resultSet.getObject("open_date", LocalDate.class));
            counts.add(resultSet.getLong("device_count"));
        });
        return toDailyCountRows(dates, counts);
    }

    /** 최근 7일 좋아요 많은 기사 20개 */
    public List<AdminLikedArticleRow> loadMostLikedArticles() {
        LocalDate since = SeoulCalendar.toSeoulDate(clock.instant()).minusDays(LIKE_RANKING_DAYS - 1);
        return namedParameterJdbcTemplate.query(LIKED_ARTICLES_SQL, new MapSqlParameterSource()
                        .addValue("since", toStartTimestamp(since)).addValue("limit", LIKED_ARTICLE_LIMIT),
                (resultSet, rowNumber) -> new AdminLikedArticleRow(resultSet.getLong("id"),
                        resultSet.getString("display_title"), resultSet.getLong("period_count"),
                        resultSet.getLong("total_count")));
    }

    /** 최근 14일 일별 좋아요 수 (최신 먼저) */
    public List<AdminDailyCountRow> loadDailyLikes() {
        LocalDate since = SeoulCalendar.toSeoulDate(clock.instant()).minusDays(DAILY_LIKE_DAYS - 1);
        List<LocalDate> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        namedParameterJdbcTemplate.query(DAILY_LIKE_SQL, new MapSqlParameterSource("since", toStartTimestamp(since)),
                resultSet -> {
                    dates.add(resultSet.getObject("like_date", LocalDate.class));
                    counts.add(resultSet.getLong("like_count"));
                });
        return toDailyCountRows(dates, counts);
    }

    /** 알림 누름률 재료 (푸시 접수·알림 누름 오늘·7일·30일) */
    public List<AdminUsageCountRow> loadNotificationOpenRows() {
        return adminUsageCountService.summarize(List.of(ApiUsageGroup.PUSH_ACCEPTED, ApiUsageGroup.NOTIFICATION_OPEN));
    }

    /** 분자 ÷ 분모 % (분모 0 이면 null) */
    public static Integer toPercent(long numerator, long denominator) {
        return denominator <= 0 ? null : (int) Math.round(numerator * (double) PERCENT / denominator);
    }

    private List<AdminCohortRow> loadCohortRows(LocalDate since, LocalDate until, ClientPlatform platform, LocalDate today) {
        return namedParameterJdbcTemplate.query(COHORT_SQL, new MapSqlParameterSource()
                        .addValue("since", since).addValue("until", until)
                        .addValue("platform", platform == null ? "" : platform.name()),
                (resultSet, rowNumber) -> {
                    LocalDate cohortWeekStart = resultSet.getObject("cohort_week_start", LocalDate.class);
                    long firstDayCount = resultSet.getLong("day0_count");
                    return new AdminCohortRow(cohortWeekStart, firstDayCount,
                            toMaturePercent(resultSet.getLong("day1_count"), firstDayCount, cohortWeekStart, 1, today),
                            toMaturePercent(resultSet.getLong("day7_count"), firstDayCount, cohortWeekStart, 7, today),
                            toMaturePercent(resultSet.getLong("day30_count"), firstDayCount, cohortWeekStart, 30, today));
                });
    }

    // 그 주 마지막 날(일요일)의 N일 뒤가 오늘 이전이어야 비율을 보임 (아직이면 null)
    private static Integer toMaturePercent(long returnedCount, long firstDayCount, LocalDate cohortWeekStart,
                                           int dayOffset, LocalDate today) {
        boolean isMature = !cohortWeekStart.plusDays(6 + dayOffset).isAfter(today.minusDays(1));
        return isMature ? toPercent(returnedCount, firstDayCount) : null;
    }

    private long countActiveDevices(LocalDate openDate) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select coalesce(sum(open_count), 0) from app_open_daily where open_date = :openDate",
                new MapSqlParameterSource("openDate", openDate), Long.class);
        return count == null ? 0 : count;
    }

    private long countLikesSince(LocalDate since) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from article_like where created_at >= :since",
                new MapSqlParameterSource("since", toStartTimestamp(since)), Long.class);
        return count == null ? 0 : count;
    }

    private Map<ApiUsageGroup, AdminUsageCountRow> loadUsageByGroup(List<ApiUsageGroup> usageGroups) {
        Map<ApiUsageGroup, AdminUsageCountRow> usageByGroup = new HashMap<>();
        adminUsageCountService.summarize(usageGroups).forEach(row -> usageByGroup.put(row.usageGroup(), row));
        return usageByGroup;
    }

    // 막대 길이: 기간 최댓값 대비 %
    private static List<AdminDailyCountRow> toDailyCountRows(List<LocalDate> dates, List<Long> counts) {
        long maximumCount = counts.stream().mapToLong(Long::longValue).max().orElse(0);
        List<AdminDailyCountRow> dailyRows = new ArrayList<>();
        for (int index = 0; index < dates.size(); index++) {
            long count = counts.get(index);
            dailyRows.add(new AdminDailyCountRow(dates.get(index), count,
                    maximumCount == 0 ? 0 : (int) Math.round(count * (double) PERCENT / maximumCount)));
        }
        return dailyRows;
    }

    private static LocalDate toWeekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // 서울 날짜 0시 > 시각
    private static Timestamp toStartTimestamp(LocalDate seoulDate) {
        return Timestamp.from(ZonedDateTime.of(seoulDate.atStartOfDay(), SeoulCalendar.SEOUL).toInstant());
    }
}
