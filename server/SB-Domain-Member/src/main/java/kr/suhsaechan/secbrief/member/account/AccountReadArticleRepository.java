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
 * 계정 읽은 소식 (account_read_article): 더하기(다시 읽으면 시각 갱신)·최근 N건 남기기·최근순 번호·통째로 바꾸기
 */
@Repository
@RequiredArgsConstructor
public class AccountReadArticleRepository {

    // 없는 기사는 넣지 않음, 같은 기사는 늦은 시각으로
    private static final String UPSERT_IF_ARTICLE_EXISTS_SQL = """
            insert into account_read_article (account_id, article_id, read_at)
            select :accountId, a.id, :readAt from article a where a.id = :articleId
            on conflict (account_id, article_id) do update
               set read_at = greatest(account_read_article.read_at, excluded.read_at)
            """;
    // 최근 keepCount 건 밖의 행 지우기 (같은 시각은 번호 큰 쪽 먼저)
    private static final String TRIM_SQL = """
            delete from account_read_article r
             where r.account_id = :accountId
               and r.article_id not in (select article_id from account_read_article
                                         where account_id = :accountId
                                         order by read_at desc, article_id desc limit :keepCount)
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 읽음 더하기 > 최근 keepCount 건만 남김 (readAtByArticleId 는 넣는 순서대로) */
    public void addAll(long accountId, Map<Long, Instant> readAtByArticleId, int keepCount) {
        MapSqlParameterSource[] batchParameters = readAtByArticleId.entrySet().stream()
                .map(entry -> new MapSqlParameterSource()
                        .addValue("accountId", accountId).addValue("articleId", entry.getKey())
                        .addValue("readAt", Timestamp.from(entry.getValue())))
                .toArray(MapSqlParameterSource[]::new);
        namedParameterJdbcTemplate.batchUpdate(UPSERT_IF_ARTICLE_EXISTS_SQL, batchParameters);
        namedParameterJdbcTemplate.update(TRIM_SQL, Map.of("accountId", accountId, "keepCount", keepCount));
    }

    /** 최근 읽은 순 기사 번호 (최대 limit) */
    public List<Long> findRecentArticleIds(long accountId, int limit) {
        return namedParameterJdbcTemplate.queryForList("""
                select article_id from account_read_article where account_id = :accountId
                 order by read_at desc, article_id desc limit :limit
                """, Map.of("accountId", accountId, "limit", limit), Long.class);
    }

    /** 통째로 바꾸기 (로그인 합치기 결과: 앞이 최근) */
    public void replaceAll(long accountId, List<Long> recentFirstArticleIds, Instant now) {
        namedParameterJdbcTemplate.update("delete from account_read_article where account_id = :accountId",
                Map.of("accountId", accountId));
        // 순서를 시각으로 남김: 앞 항목일수록 늦은 시각 (1밀리초 간격)
        MapSqlParameterSource[] batchParameters = new MapSqlParameterSource[recentFirstArticleIds.size()];
        for (int index = 0; index < recentFirstArticleIds.size(); index++) {
            batchParameters[index] = new MapSqlParameterSource()
                    .addValue("accountId", accountId).addValue("articleId", recentFirstArticleIds.get(index))
                    .addValue("readAt", Timestamp.from(now.minusMillis(index)));
        }
        namedParameterJdbcTemplate.batchUpdate(UPSERT_IF_ARTICLE_EXISTS_SQL, batchParameters);
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from account_read_article where account_id = :accountId",
                Map.of("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }
}
