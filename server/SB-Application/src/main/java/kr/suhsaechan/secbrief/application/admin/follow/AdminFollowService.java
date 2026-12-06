package kr.suhsaechan.secbrief.application.admin.follow;

import java.sql.Timestamp;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.admin.retention.AdminDailyCountRow;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * 관리자 관심 있어요 지표 (#317): 일별 따라간 수, 관심 많은 사안 20개, 후속 알림 보냄·누름
 * 재료는 건수 표만 (account_followed_article, notification), 계정 식별값 없음
 */
@Service
@RequiredArgsConstructor
public class AdminFollowService {

    // 일별 14일, 많은 사안 20개, 최근 기간 7일·30일 (오늘 포함)
    static final int DAILY_FOLLOW_DAYS = 14;
    static final int MOST_FOLLOWED_STORY_LIMIT = 20;
    private static final int RECENT_WEEK_DAYS = 7;
    private static final int RECENT_MONTH_DAYS = 30;
    private static final String FOLLOWED_STORY_ALERT_SENT_LABEL = "후속 알림 보냄 (기기 기준)";
    private static final String FOLLOWED_STORY_ALERT_OPENED_LABEL = "후속 알림 누름 (보낸 날 기준)";

    private static final String DAILY_FOLLOW_SQL = """
            select (followed_at at time zone 'Asia/Seoul')::date as follow_date, count(*) as follow_count
              from account_followed_article where followed_at >= :since group by 1 order by 1 desc
            """;
    // 사안 단위로 묶음: 묶음이 있으면 묶음, 없으면 기사 1건 (한 계정이 같은 사안의 기사를 둘 눌러도 1명)
    private static final String MOST_FOLLOWED_STORIES_SQL = """
            with followed as (
                select f.account_id, f.article_id, f.followed_at, m.story_id
                  from account_followed_article f
                  join article base on base.id = f.article_id and base.withdrawn_at is null
                  left join article_story_member m on m.article_id = f.article_id
            ), grouped as (
                select count(distinct account_id) as total_count,
                       count(distinct account_id) filter (where followed_at >= :since) as recent_count,
                       (array_agg(article_id order by article_id desc))[1] as representative_article_id
                  from followed
                 group by case when story_id is null then 'article:' || article_id else 'story:' || story_id end
            )
            select g.representative_article_id, coalesce(nullif(a.translated_title, ''), a.title) as display_title,
                   g.total_count, g.recent_count
              from grouped g join article a on a.id = g.representative_article_id
             order by g.total_count desc, g.recent_count desc, g.representative_article_id desc
             limit :limit
            """;
    // 보냄 = 알림 기록 수, 누름 = 그 기록들의 open_count 합 (누른 날이 아니라 보낸 날에 더함)
    private static final String FOLLOWED_STORY_ALERT_COUNT_SQL = """
            select count(*) filter (where created_at >= :todayStart) as today_sent,
                   count(*) filter (where created_at >= :weekStart) as week_sent,
                   count(*) as month_sent,
                   coalesce(sum(open_count) filter (where created_at >= :todayStart), 0) as today_opened,
                   coalesce(sum(open_count) filter (where created_at >= :weekStart), 0) as week_opened,
                   coalesce(sum(open_count), 0) as month_opened
              from notification where kind = 'FOLLOWED_STORY_UPDATE' and created_at >= :monthStart
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final Clock clock;

    /** 최근 14일 일별 따라간 수 (최신 먼저, 지금 남아 있는 관심을 따라간 날로 셈) */
    public List<AdminDailyCountRow> loadDailyFollows() {
        LocalDate since = toSeoulToday().minusDays(DAILY_FOLLOW_DAYS - 1);
        List<LocalDate> dates = new ArrayList<>();
        List<Long> counts = new ArrayList<>();
        namedParameterJdbcTemplate.query(DAILY_FOLLOW_SQL, new MapSqlParameterSource("since", toStartTimestamp(since)),
                resultSet -> {
                    dates.add(resultSet.getObject("follow_date", LocalDate.class));
                    counts.add(resultSet.getLong("follow_count"));
                });
        return AdminDailyCountRow.fromCounts(dates, counts);
    }

    /** 지금 관심 많은 사안 20개 (따라가는 계정 수 순) */
    public List<AdminFollowedStoryRow> loadMostFollowedStories() {
        LocalDate recentStart = toSeoulToday().minusDays(RECENT_WEEK_DAYS - 1);
        return namedParameterJdbcTemplate.query(MOST_FOLLOWED_STORIES_SQL, new MapSqlParameterSource()
                        .addValue("since", toStartTimestamp(recentStart)).addValue("limit", MOST_FOLLOWED_STORY_LIMIT),
                (resultSet, rowNumber) -> new AdminFollowedStoryRow(resultSet.getLong("representative_article_id"),
                        resultSet.getString("display_title"), resultSet.getLong("total_count"),
                        resultSet.getLong("recent_count")));
    }

    /** 후속 알림 보냄·누름 (발송이 모두 실패해 지운 기록은 빠짐) */
    public List<AdminPeriodCountRow> loadFollowedStoryAlertRows() {
        LocalDate today = toSeoulToday();
        return namedParameterJdbcTemplate.queryForObject(FOLLOWED_STORY_ALERT_COUNT_SQL,
                new MapSqlParameterSource()
                        .addValue("todayStart", toStartTimestamp(today))
                        .addValue("weekStart", toStartTimestamp(today.minusDays(RECENT_WEEK_DAYS - 1)))
                        .addValue("monthStart", toStartTimestamp(today.minusDays(RECENT_MONTH_DAYS - 1))),
                (resultSet, rowNumber) -> List.of(
                        new AdminPeriodCountRow(FOLLOWED_STORY_ALERT_SENT_LABEL, resultSet.getLong("today_sent"),
                                resultSet.getLong("week_sent"), resultSet.getLong("month_sent")),
                        new AdminPeriodCountRow(FOLLOWED_STORY_ALERT_OPENED_LABEL, resultSet.getLong("today_opened"),
                                resultSet.getLong("week_opened"), resultSet.getLong("month_opened"))));
    }

    private LocalDate toSeoulToday() {
        return SeoulCalendar.toSeoulDate(clock.instant());
    }

    // 서울 날짜 0시 > 시각
    private static Timestamp toStartTimestamp(LocalDate seoulDate) {
        return Timestamp.from(ZonedDateTime.of(seoulDate.atStartOfDay(), SeoulCalendar.SEOUL).toInstant());
    }
}
