package kr.suhsaechan.secbrief.member.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 관심 있어요 (account_followed_article): 따라가기(이미 있으면 그대로)·풀기·개수·사안별 지금 값·확인 시각 갱신
 * 사안 기사: 누른 기사의 묶음 구성원, 묶음이 없으면 같은 CVE 를 가진 기사 (누른 기사 포함, 철회 제외)
 * 새 소식: 누른 기사를 뺀 사안 기사 중 마지막 확인 뒤 들어온 것 (묶음은 묶인 시각, CVE 는 받은 시각)
 */
@Repository
@RequiredArgsConstructor
public class AccountFollowedArticleRepository {

    private static final String INSERT_IF_ARTICLE_EXISTS_SQL = """
            insert into account_followed_article (account_id, article_id, followed_at, last_checked_at)
            select :accountId, a.id, :followedAt, :followedAt from article a where a.id = :articleId and a.withdrawn_at is null
            on conflict (account_id, article_id) do nothing
            """;
    private static final String EXISTS_FOLLOWABLE_ARTICLE_SQL =
            "select exists (select 1 from article where id = :articleId and withdrawn_at is null)";

    // 계정 화면용 개수: 관심 수, 그중 마지막 확인 뒤 새 기사가 있는 수 (사안 기사 기준은 STORY_ARTICLE_CTE 와 같음)
    private static final String COUNT_FOLLOWED_SQL = """
            select count(*) as followed_count,
                   count(*) filter (where case when m.story_id is not null then exists (
                       select 1 from article_story_member member
                         join article a on a.id = member.article_id and a.withdrawn_at is null
                        where member.story_id = m.story_id and member.article_id <> f.article_id
                          and member.joined_at > f.last_checked_at)
                   else exists (
                       select 1 from article_cve own
                         join article_cve other on other.cve_id = own.cve_id
                         join article a on a.id = other.article_id and a.withdrawn_at is null
                        where own.article_id = f.article_id and other.article_id <> f.article_id
                          and a.collected_at > f.last_checked_at)
                   end) as with_news_count
              from account_followed_article f
              join article base on base.id = f.article_id and base.withdrawn_at is null
              left join article_story_member m on m.article_id = f.article_id
             where f.account_id = :accountId
            """;

    // 사안별 기사 (followed: 대상 관심 1건씩, story_article: 그 사안의 기사와 들어온 시각)
    private static final String STORY_ARTICLE_CTE_TEMPLATE = """
            with followed as (
                select f.account_id, f.article_id, f.followed_at, f.last_checked_at, f.last_alerted_at, m.story_id
                  from account_followed_article f
                  join article base on base.id = f.article_id and base.withdrawn_at is null
                  left join article_story_member m on m.article_id = f.article_id
                 %s
            ), story_article as (
                select f.account_id, f.article_id as followed_article_id, a.id, a.published_at, member.joined_at as entered_at
                  from followed f
                  join article_story_member member on member.story_id = f.story_id
                  join article a on a.id = member.article_id and a.withdrawn_at is null
                union
                select f.account_id, f.article_id, a.id, a.published_at, a.collected_at
                  from followed f
                  join article_cve own on own.article_id = f.article_id
                  join article_cve other on other.cve_id = own.cve_id
                  join article a on a.id = other.article_id and a.withdrawn_at is null
                 where f.story_id is null
                union
                select f.account_id, f.article_id, a.id, a.published_at, a.collected_at
                  from followed f
                  join article a on a.id = f.article_id
                 where f.story_id is null
            )
            """;
    // 후속 알림을 켠 계정의 관심 사안에 그 기사가 있는지
    private static final String IS_STORY_ALERT_WANTED_SQL = STORY_ARTICLE_CTE_TEMPLATE.formatted("""
            join account owner on owner.id = f.account_id and owner.is_followed_story_alert_enabled
            where f.account_id = :accountId""") + """
            select exists (select 1 from story_article where id = :articleId)
            """;
    // 최근에 따라간 순
    private static final String FIND_ROWS_SQL = STORY_ARTICLE_CTE_TEMPLATE.formatted("where f.account_id = :accountId") + """
            select f.article_id, f.story_id,
                   count(distinct s.id) as article_count,
                   count(distinct s.id) filter (where s.id <> f.article_id and s.entered_at > f.last_checked_at) as new_article_count,
                   max(s.published_at) as last_published_at
              from followed f
              join story_article s on s.account_id = f.account_id and s.followed_article_id = f.article_id
             group by f.article_id, f.story_id, f.followed_at
             order by f.followed_at desc, f.article_id desc
            """;
    // 후속 알림 대상: 알림 켠 계정(삭제 예정 아님)의 관심 중 마지막 확인·알림 뒤 새 기사가 있는 것
    // 같은 사안(사안 기사가 겹치는 관심) 가운데 하나라도 오늘 알렸으면 제외
    private static final String FIND_ALERT_CANDIDATES_SQL = STORY_ARTICLE_CTE_TEMPLATE.formatted("""
            join account owner on owner.id = f.account_id and owner.is_followed_story_alert_enabled
            where exists (select 1 from push_device d where d.account_id = f.account_id)""") + """
            , alerted_today as (
                select distinct mine.account_id, mine.followed_article_id
                  from followed done
                  join story_article alerted on alerted.account_id = done.account_id and alerted.followed_article_id = done.article_id
                  join story_article mine on mine.account_id = alerted.account_id and mine.id = alerted.id
                 where done.last_alerted_at >= :alertedBefore
            )
            select f.account_id, f.article_id, f.story_id,
                   count(distinct s.id) as new_article_count,
                   (array_agg(s.id order by s.entered_at desc, s.id desc))[1] as latest_article_id
              from followed f
              join story_article s on s.account_id = f.account_id and s.followed_article_id = f.article_id
             where s.id <> f.article_id and s.entered_at > greatest(f.last_checked_at, coalesce(f.last_alerted_at, f.last_checked_at))
               and s.entered_at >= :enteredAfter
               and not exists (select 1 from alerted_today t
                                where t.account_id = f.account_id and t.followed_article_id = f.article_id)
             group by f.account_id, f.article_id, f.story_id
             order by f.account_id, f.article_id
             limit :maximumCount
            """;

    // 알림 시각 표시: 알린 관심 + 같은 사안의 다른 관심 (다음 날 같은 기사로 다시 알리지 않게)
    private static final String MARK_STORY_ALERTED_SQL = STORY_ARTICLE_CTE_TEMPLATE.formatted("where f.account_id = :accountId") + """
            update account_followed_article set last_alerted_at = :alertedAt
             where account_id = :accountId
               and (article_id = :articleId or article_id in (
                    select other.followed_article_id
                      from story_article mine
                      join story_article other on other.id = mine.id
                     where mine.followed_article_id = :articleId))
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 따라가기 (이미 있으면 그대로, 없는 기사는 넣지 않음) */
    public void followIfArticleExists(long accountId, long articleId, Instant followedAt) {
        namedParameterJdbcTemplate.update(INSERT_IF_ARTICLE_EXISTS_SQL, new MapSqlParameterSource()
                .addValue("accountId", accountId).addValue("articleId", articleId)
                .addValue("followedAt", Timestamp.from(followedAt)));
    }

    public boolean isStoryAlertWanted(long accountId, long articleId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(IS_STORY_ALERT_WANTED_SQL,
                Map.of("accountId", accountId, "articleId", articleId), Boolean.class));
    }

    public boolean isFollowing(long accountId, long articleId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(
                "select exists (select 1 from account_followed_article where account_id = :accountId and article_id = :articleId)",
                Map.of("accountId", accountId, "articleId", articleId), Boolean.class));
    }

    public void delete(long accountId, long articleId) {
        namedParameterJdbcTemplate.update(
                "delete from account_followed_article where account_id = :accountId and article_id = :articleId",
                Map.of("accountId", accountId, "articleId", articleId));
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from account_followed_article where account_id = :accountId",
                Map.of("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }

    public boolean existsFollowableArticle(long articleId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(EXISTS_FOLLOWABLE_ARTICLE_SQL,
                Map.of("articleId", articleId), Boolean.class));
    }

    public FollowedArticleCounts countFollowed(long accountId) {
        return namedParameterJdbcTemplate.queryForObject(COUNT_FOLLOWED_SQL, Map.of("accountId", accountId),
                (resultSet, rowNumber) -> new FollowedArticleCounts(resultSet.getInt("followed_count"),
                        resultSet.getInt("with_news_count")));
    }

    public List<FollowedArticleRow> findRows(long accountId) {
        return namedParameterJdbcTemplate.query(FIND_ROWS_SQL, Map.of("accountId", accountId),
                (resultSet, rowNumber) -> new FollowedArticleRow(resultSet.getLong("article_id"),
                        resultSet.getObject("story_id", Long.class), resultSet.getInt("article_count"),
                        resultSet.getInt("new_article_count"), resultSet.getTimestamp("last_published_at").toInstant()));
    }

    /** alertedBefore: 오늘(서울) 0시, 그 뒤에 알린 사안은 제외. enteredAfter: 그 전에 들어온 기사는 새 소식으로 알리지 않음 */
    public List<FollowedStoryAlertCandidate> findAlertCandidates(Instant alertedBefore, Instant enteredAfter, int maximumCount) {
        return namedParameterJdbcTemplate.query(FIND_ALERT_CANDIDATES_SQL,
                new MapSqlParameterSource("alertedBefore", Timestamp.from(alertedBefore))
                        .addValue("enteredAfter", Timestamp.from(enteredAfter))
                        .addValue("maximumCount", maximumCount),
                (resultSet, rowNumber) -> new FollowedStoryAlertCandidate(resultSet.getLong("account_id"),
                        resultSet.getLong("article_id"), resultSet.getObject("story_id", Long.class),
                        resultSet.getInt("new_article_count"), resultSet.getLong("latest_article_id")));
    }

    public void markStoryAlerted(long accountId, long articleId, Instant alertedAt) {
        namedParameterJdbcTemplate.update(MARK_STORY_ALERTED_SQL,
                new MapSqlParameterSource().addValue("accountId", accountId).addValue("articleId", articleId)
                        .addValue("alertedAt", Timestamp.from(alertedAt)));
    }

    /** 관심 사안 목록을 열었음 > 지금까지는 새 소식 아님 */
    public void markAllChecked(long accountId, Instant checkedAt) {
        namedParameterJdbcTemplate.update(
                "update account_followed_article set last_checked_at = :checkedAt where account_id = :accountId",
                new MapSqlParameterSource().addValue("accountId", accountId).addValue("checkedAt", Timestamp.from(checkedAt)));
    }
}
