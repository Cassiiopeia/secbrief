package kr.suhsaechan.secbrief.member.reaction;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 기사 좋아요 (article_like, 계정만): 누르기(이미 있으면 그대로)·풀기·기사별 수·계정별 수
 */
@Repository
@RequiredArgsConstructor
public class ArticleLikeRepository {

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 누르기 (기본 키 충돌 = 이미 누름 > 그대로) */
    public void addIfAbsent(long articleId, long accountId, Instant now) {
        namedParameterJdbcTemplate.update("""
                insert into article_like (article_id, account_id, created_at)
                values (:articleId, :accountId, :createdAt)
                on conflict do nothing
                """, toParameters(articleId, accountId).addValue("createdAt", Timestamp.from(now)));
    }

    public void remove(long articleId, long accountId) {
        namedParameterJdbcTemplate.update("delete from article_like where article_id = :articleId and account_id = :accountId",
                toParameters(articleId, accountId));
    }

    public long countByArticleId(long articleId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from article_like where article_id = :articleId",
                new MapSqlParameterSource("articleId", articleId), Long.class);
        return count == null ? 0 : count;
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from article_like where account_id = :accountId",
                new MapSqlParameterSource("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }

    public boolean isLikedBy(long articleId, long accountId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(
                "select exists (select 1 from article_like where article_id = :articleId and account_id = :accountId)",
                toParameters(articleId, accountId), Boolean.class));
    }

    /** 최근에 누른 순 최대 limit 건, 앞 쪽 마지막 항목 다음부터 (처음이면 before 둘 다 null) */
    public List<LikedArticleEntry> findRecentByAccountId(long accountId, Instant beforeLikedAt, Long beforeArticleId, int limit) {
        MapSqlParameterSource parameters = new MapSqlParameterSource().addValue("accountId", accountId).addValue("limit", limit);
        String beforeCondition = "";
        if (beforeLikedAt != null) {
            beforeCondition = " and (created_at, article_id) < (:beforeLikedAt, :beforeArticleId)";
            parameters.addValue("beforeLikedAt", Timestamp.from(beforeLikedAt)).addValue("beforeArticleId", beforeArticleId);
        }
        return namedParameterJdbcTemplate.query(
                "select article_id, created_at from article_like where account_id = :accountId" + beforeCondition
                        + " order by created_at desc, article_id desc limit :limit",
                parameters, (resultSet, rowNumber) -> new LikedArticleEntry(resultSet.getLong("article_id"),
                        resultSet.getTimestamp("created_at").toInstant()));
    }

    private static MapSqlParameterSource toParameters(long articleId, long accountId) {
        return new MapSqlParameterSource().addValue("articleId", articleId).addValue("accountId", accountId);
    }
}
