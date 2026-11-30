package kr.suhsaechan.secbrief.application.health.source;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.entity.CollectRun;
import kr.suhsaechan.secbrief.advisory.entity.CollectRunCounts;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 출처 이상 감지 조회 (#167): 기사 게시 기준선·첫 게시, 최근 수집 기록, 수집 집계, 마지막 활동, 최근 제목 중복, 14일 그래프
 * 출처마다 여러 번 부르지 않고 출처 전체를 한 번에 읽음 (판정 틱 10분)
 */
@Repository
@RequiredArgsConstructor
public class SourceHealthQueryRepository {

    // 출처마다 읽는 최근 수집 수 (연속 판정에 충분한 만큼)
    static final int RECENT_RUN_LIMIT = 30;
    // 마지막 활동을 찾는 수집 기록 기간 (그보다 오래되면 기사 수집 시각으로)
    private static final Duration ACTIVITY_LOOKBACK = Duration.ofDays(60);
    // 제목 중복을 찾는 같은 출처 기존 글 기간
    private static final Duration DUPLICATE_TITLE_LOOKBACK = Duration.ofDays(30);

    // 출처 항목 = 기사 + 논문 (#193: 논문 출처도 같은 기준선·제목 중복 판정)
    private static final String SOURCE_ITEM_TABLE = """
            (select id, source_id, title, published_at, collected_at from article
             union all
             select id, source_id, title, published_at, collected_at from paper)""";

    // 요일(ISO)·시(서울)별 게시 건수
    private static final String PUBLISHED_HOUR_COUNT_SQL = """
            select source_id,
                   extract(isodow from published_at at time zone 'Asia/Seoul')::int as iso_day_of_week,
                   extract(hour from published_at at time zone 'Asia/Seoul')::int as hour_of_day,
                   count(*) as article_count
            from %s source_item
            where published_at >= :baselineStart and published_at < :todayStart
            group by source_id, iso_day_of_week, hour_of_day
            """.formatted(SOURCE_ITEM_TABLE);

    // 출처별 첫 게시·첫 수집·마지막 수집 시각
    private static final String ARTICLE_RANGE_SQL = """
            select source_id, min(published_at) as first_published_at, min(collected_at) as first_collected_at,
                   max(collected_at) as last_collected_at
            from %s source_item
            group by source_id
            """.formatted(SOURCE_ITEM_TABLE);

    // 출처별 최근 끝난 수집 (최신순 RECENT_RUN_LIMIT 개)
    private static final String RECENT_RUN_SQL = """
            select source_id, started_at, finished_at, status, new_count, merged_count, fetched_count, rejected_count,
                   http_status, error_code
            from (select run.*, row_number() over (partition by source_id order by started_at desc) as run_order
                  from collect_run run
                  where finished_at is not null and started_at >= :twoWeeksStart) ranked
            where run_order <= :recentRunLimit
            order by source_id, started_at desc
            """;

    // 출처별 수집 집계 (실패: 형식 오류·배포 중단 제외, 본문 받은 성공: 304·항목 수 없는 기록 제외)
    private static final String RUN_STATISTICS_SQL = """
            select source_id,
                   count(*) filter (where started_at >= :lastDayStart) as attempt_count_last_day,
                   count(*) filter (where started_at >= :lastDayStart and status = :failedStatus
                                    and error_code not in (:excludedErrorCodes)) as failure_count_last_day,
                   count(*) as attempt_count_two_weeks,
                   count(*) filter (where status = :failedStatus
                                    and error_code not in (:excludedErrorCodes)) as failure_count_two_weeks,
                   count(*) filter (where status = :successStatus and fetched_count is not null
                                    and coalesce(http_status, 0) <> :notModifiedStatus) as fetched_run_count_two_weeks,
                   count(*) filter (where status = :successStatus and fetched_count = 0
                                    and coalesce(http_status, 0) <> :notModifiedStatus) as empty_fetch_run_count_two_weeks,
                   coalesce(sum(new_count) filter (where started_at >= :lastSixHoursStart and status = :successStatus), 0)
                       as new_count_last_six_hours
            from collect_run
            where finished_at is not null and started_at >= :twoWeeksStart
            group by source_id
            """;

    // 출처별 새 글·합친 글이 있던 마지막 수집 끝 시각
    private static final String LAST_ACTIVITY_SQL = """
            select source_id, max(finished_at) as last_activity_at
            from collect_run
            where status = :successStatus and started_at >= :activityStart
              and (new_count > 0 or coalesce(merged_count, 0) > 0)
            group by source_id
            """;

    // 출처별 최근 6시간 수집 글 수, 그중 같은 출처 30일 안 이전 글과 제목이 같은 글 수
    private static final String DUPLICATE_TITLE_SQL = """
            select recent.source_id, count(*) as collected_count,
                   count(*) filter (where exists (
                       select 1 from %s earlier
                       where earlier.source_id = recent.source_id and earlier.id <> recent.id
                         and earlier.title = recent.title
                         and earlier.collected_at >= :duplicateStart and earlier.collected_at < recent.collected_at
                   )) as duplicate_title_count
            from %s recent
            where recent.collected_at >= :lastSixHoursStart
            group by recent.source_id
            """.formatted(SOURCE_ITEM_TABLE, SOURCE_ITEM_TABLE);

    // 출처 1곳 14일 그래프: 서울 날짜별 새 글(기사 수집 시각: 수집 기록이 없던 날도 셈), 실패·받은 항목·못 읽은 항목(수집 기록)
    private static final String DAILY_RUN_SQL = """
            select coalesce(runs.collect_date, articles.collect_date) as collect_date,
                   coalesce(articles.new_count, 0) as new_count,
                   coalesce(runs.failure_count, 0) as failure_count,
                   coalesce(runs.fetched_count, 0) as fetched_count,
                   coalesce(runs.rejected_count, 0) as rejected_count
            from (select (started_at at time zone 'Asia/Seoul')::date as collect_date,
                         count(*) filter (where status = :failedStatus) as failure_count,
                         sum(fetched_count) as fetched_count,
                         sum(rejected_count) as rejected_count
                  from collect_run
                  where source_id = :sourceId and finished_at is not null and started_at >= :start
                  group by 1) runs
            full outer join (select (collected_at at time zone 'Asia/Seoul')::date as collect_date, count(*) as new_count
                             from %s source_item
                             where source_id = :sourceId and collected_at >= :start
                             group by 1) articles on articles.collect_date = runs.collect_date
            """.formatted(SOURCE_ITEM_TABLE);

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 출처 id > 요일·시 게시 건수 (기간 [오늘 0시 - 56일, 오늘 0시)) */
    public Map<Long, List<PublishedHourCount>> findPublishedHourCounts(Instant now) {
        Instant todayStart = SeoulCalendar.startOfToday(now);
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("baselineStart", toOffsetDateTime(todayStart.minus(Duration.ofDays(SourceCollectBaseline.BASELINE_DAYS))))
                .addValue("todayStart", toOffsetDateTime(todayStart));
        Map<Long, List<PublishedHourCount>> hourCountsBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query(PUBLISHED_HOUR_COUNT_SQL, parameters, resultSet -> {
            hourCountsBySourceId.computeIfAbsent(resultSet.getLong("source_id"), sourceId -> new ArrayList<>())
                    .add(new PublishedHourCount(resultSet.getInt("iso_day_of_week"), resultSet.getInt("hour_of_day"),
                            resultSet.getLong("article_count")));
        });
        return hourCountsBySourceId;
    }

    public Map<Long, SourceArticleRange> findArticleRanges() {
        Map<Long, SourceArticleRange> rangeBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query(ARTICLE_RANGE_SQL, new MapSqlParameterSource(), resultSet -> {
            rangeBySourceId.put(resultSet.getLong("source_id"), new SourceArticleRange(
                    toInstant(resultSet, "first_published_at"), toInstant(resultSet, "first_collected_at"),
                    toInstant(resultSet, "last_collected_at")));
        });
        return rangeBySourceId;
    }

    /** 출처 id > 최근 14일 끝난 수집 (최신순, 최대 30개) */
    public Map<Long, List<SourceCollectRunSample>> findRecentRuns(Instant now) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("twoWeeksStart", toOffsetDateTime(now.minus(SourceHealthSnapshotLoader.STATISTICS_PERIOD)))
                .addValue("recentRunLimit", RECENT_RUN_LIMIT);
        Map<Long, List<SourceCollectRunSample>> runsBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query(RECENT_RUN_SQL, parameters, resultSet -> {
            runsBySourceId.computeIfAbsent(resultSet.getLong("source_id"), sourceId -> new ArrayList<>())
                    .add(toRunSample(resultSet));
        });
        return runsBySourceId;
    }

    public Map<Long, SourceRunStatistics> findRunStatistics(Instant now) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("twoWeeksStart", toOffsetDateTime(now.minus(SourceHealthSnapshotLoader.STATISTICS_PERIOD)))
                .addValue("lastDayStart", toOffsetDateTime(now.minus(Duration.ofDays(1))))
                .addValue("lastSixHoursStart", toOffsetDateTime(now.minus(SourceHealthSnapshotLoader.RECENT_WINDOW)))
                .addValue("failedStatus", CollectStatus.FAILED.name())
                .addValue("successStatus", CollectStatus.SUCCESS.name())
                .addValue("notModifiedStatus", CollectRunCounts.HTTP_STATUS_NOT_MODIFIED)
                .addValue("excludedErrorCodes", List.of(ErrorCode.FEED_PARSE_ERROR.name(), CollectRun.INTERRUPTED_ERROR_CODE));
        Map<Long, SourceRunStatistics> statisticsBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query(RUN_STATISTICS_SQL, parameters, resultSet -> {
            statisticsBySourceId.put(resultSet.getLong("source_id"), new SourceRunStatistics(
                    resultSet.getInt("attempt_count_last_day"), resultSet.getInt("failure_count_last_day"),
                    resultSet.getInt("attempt_count_two_weeks"), resultSet.getInt("failure_count_two_weeks"),
                    resultSet.getInt("fetched_run_count_two_weeks"), resultSet.getInt("empty_fetch_run_count_two_weeks"),
                    resultSet.getInt("new_count_last_six_hours")));
        });
        return statisticsBySourceId;
    }

    public Map<Long, Instant> findLastActivityTimes(Instant now) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("successStatus", CollectStatus.SUCCESS.name())
                .addValue("activityStart", toOffsetDateTime(now.minus(ACTIVITY_LOOKBACK)));
        Map<Long, Instant> lastActivityBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query(LAST_ACTIVITY_SQL, parameters, resultSet -> {
            lastActivityBySourceId.put(resultSet.getLong("source_id"), toInstant(resultSet, "last_activity_at"));
        });
        return lastActivityBySourceId;
    }

    public Map<Long, SourceRecentTitleCount> findRecentTitleCounts(Instant now) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("lastSixHoursStart", toOffsetDateTime(now.minus(SourceHealthSnapshotLoader.RECENT_WINDOW)))
                .addValue("duplicateStart", toOffsetDateTime(now.minus(DUPLICATE_TITLE_LOOKBACK)));
        Map<Long, SourceRecentTitleCount> countsBySourceId = new HashMap<>();
        namedParameterJdbcTemplate.query(DUPLICATE_TITLE_SQL, parameters, resultSet -> {
            countsBySourceId.put(resultSet.getLong("source_id"),
                    new SourceRecentTitleCount(resultSet.getInt("collected_count"), resultSet.getInt("duplicate_title_count")));
        });
        return countsBySourceId;
    }

    /** 출처 1곳 날짜 > 하루 수집 집계 (start 이후, 수집이 없던 날은 빠짐) */
    public Map<LocalDate, SourceDailyCollectCount> findDailyCollectCounts(long sourceId, Instant start) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("sourceId", sourceId)
                .addValue("start", toOffsetDateTime(start))
                .addValue("failedStatus", CollectStatus.FAILED.name());
        Map<LocalDate, SourceDailyCollectCount> countByDate = new HashMap<>();
        namedParameterJdbcTemplate.query(DAILY_RUN_SQL, parameters, resultSet -> {
            LocalDate collectDate = resultSet.getObject("collect_date", LocalDate.class);
            countByDate.put(collectDate, new SourceDailyCollectCount(collectDate, resultSet.getInt("new_count"),
                    resultSet.getInt("failure_count"), resultSet.getInt("fetched_count"), resultSet.getInt("rejected_count")));
        });
        return countByDate;
    }

    private static SourceCollectRunSample toRunSample(ResultSet resultSet) throws SQLException {
        return new SourceCollectRunSample(toInstant(resultSet, "started_at"), toInstant(resultSet, "finished_at"),
                CollectStatus.SUCCESS.name().equals(resultSet.getString("status")), resultSet.getInt("new_count"),
                toNullableInteger(resultSet, "merged_count"), toNullableInteger(resultSet, "fetched_count"),
                toNullableInteger(resultSet, "rejected_count"), toNullableInteger(resultSet, "http_status"),
                resultSet.getString("error_code"));
    }

    private static Integer toNullableInteger(ResultSet resultSet, String columnName) throws SQLException {
        int columnValue = resultSet.getInt(columnName);
        return resultSet.wasNull() ? null : columnValue;
    }

    private static Instant toInstant(ResultSet resultSet, String columnName) throws SQLException {
        Timestamp timestamp = resultSet.getTimestamp(columnName);
        return timestamp == null ? null : timestamp.toInstant();
    }

    private static OffsetDateTime toOffsetDateTime(Instant instant) {
        return instant.atZone(SeoulCalendar.SEOUL).toOffsetDateTime();
    }
}
