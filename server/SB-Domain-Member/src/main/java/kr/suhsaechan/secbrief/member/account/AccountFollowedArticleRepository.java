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
            select :accountId, a.id, :followedAt, :followedAt from article a where a.id = :articleId
            on conflict (account_id, article_id) do nothing
            """;
    // 최근에 따라간 순
    private static final String FIND_ROWS_SQL = """
            with followed as (
                select f.article_id, f.followed_at, f.last_checked_at, m.story_id
                  from account_followed_article f
                  join article base on base.id = f.article_id and base.withdrawn_at is null
                  left join article_story_member m on m.article_id = f.article_id
                 where f.account_id = :accountId
            ), story_article as (
                select f.article_id as followed_article_id, a.id, a.published_at, member.joined_at as entered_at
                  from followed f
                  join article_story_member member on member.story_id = f.story_id
                  join article a on a.id = member.article_id and a.withdrawn_at is null
                union
                select f.article_id, a.id, a.published_at, a.collected_at
                  from followed f
                  join article_cve own on own.article_id = f.article_id
                  join article_cve other on other.cve_id = own.cve_id
                  join article a on a.id = other.article_id and a.withdrawn_at is null
                 where f.story_id is null
                union
                select f.article_id, a.id, a.published_at, a.collected_at
                  from followed f
                  join article a on a.id = f.article_id
                 where f.story_id is null
            )
            select f.article_id, f.story_id,
                   count(distinct s.id) as article_count,
                   count(distinct s.id) filter (where s.id <> f.article_id and s.entered_at > f.last_checked_at) as new_article_count,
                   max(s.published_at) as last_published_at
              from followed f
              join story_article s on s.followed_article_id = f.article_id
             group by f.article_id, f.story_id, f.followed_at
             order by f.followed_at desc, f.article_id desc
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 따라가기 (이미 있으면 그대로, 없는 기사는 넣지 않음) */
    public void followIfArticleExists(long accountId, long articleId, Instant followedAt) {
        namedParameterJdbcTemplate.update(INSERT_IF_ARTICLE_EXISTS_SQL, new MapSqlParameterSource()
                .addValue("accountId", accountId).addValue("articleId", articleId)
                .addValue("followedAt", Timestamp.from(followedAt)));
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

    public List<FollowedArticleRow> findRows(long accountId) {
        return namedParameterJdbcTemplate.query(FIND_ROWS_SQL, Map.of("accountId", accountId),
                (resultSet, rowNumber) -> new FollowedArticleRow(resultSet.getLong("article_id"),
                        resultSet.getObject("story_id", Long.class), resultSet.getInt("article_count"),
                        resultSet.getInt("new_article_count"), resultSet.getTimestamp("last_published_at").toInstant()));
    }

    /** 관심 사안 목록을 열었음 > 지금까지는 새 소식 아님 */
    public void markAllChecked(long accountId, Instant checkedAt) {
        namedParameterJdbcTemplate.update(
                "update account_followed_article set last_checked_at = :checkedAt where account_id = :accountId",
                new MapSqlParameterSource().addValue("accountId", accountId).addValue("checkedAt", Timestamp.from(checkedAt)));
    }
}
