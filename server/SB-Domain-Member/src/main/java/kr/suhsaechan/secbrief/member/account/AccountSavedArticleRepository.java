package kr.suhsaechan.secbrief.member.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 계정 저장한 소식 (account_saved_article): 저장(이미 있으면 그대로)·풀기·목록(최신 저장순)·개수·통째로 바꾸기
 * 없는 기사는 넣지 않음 (insert ... select 로 기사 있는 것만)
 */
@Repository
@RequiredArgsConstructor
public class AccountSavedArticleRepository {

    private static final String INSERT_IF_ARTICLE_EXISTS_SQL = """
            insert into account_saved_article (account_id, article_id, saved_at)
            select :accountId, a.id, :savedAt from article a where a.id = :articleId
            on conflict (account_id, article_id) do nothing
            """;
    private static final String FIND_SAVED_AT_SQL = """
            select saved_at from account_saved_article where account_id = :accountId and article_id = :articleId
            """;
    private static final String FIND_ALL_SQL = """
            select article_id, saved_at from account_saved_article
             where account_id = :accountId order by saved_at desc, article_id desc limit :limit
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 저장 (이미 있으면 그대로) > 저장 시각, 기사가 없으면 빈 값 */
    public Optional<Instant> saveIfAbsent(long accountId, long articleId, Instant savedAt) {
        namedParameterJdbcTemplate.update(INSERT_IF_ARTICLE_EXISTS_SQL, new MapSqlParameterSource()
                .addValue("accountId", accountId).addValue("articleId", articleId)
                .addValue("savedAt", Timestamp.from(savedAt)));
        return findSavedAt(accountId, articleId);
    }

    public Optional<Instant> findSavedAt(long accountId, long articleId) {
        return namedParameterJdbcTemplate.query(FIND_SAVED_AT_SQL, Map.of("accountId", accountId, "articleId", articleId),
                (resultSet, rowNumber) -> resultSet.getTimestamp("saved_at").toInstant()).stream().findFirst();
    }

    public void delete(long accountId, long articleId) {
        namedParameterJdbcTemplate.update(
                "delete from account_saved_article where account_id = :accountId and article_id = :articleId",
                Map.of("accountId", accountId, "articleId", articleId));
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from account_saved_article where account_id = :accountId",
                Map.of("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }

    /** 최신 저장순 최대 limit 건 */
    public List<SavedArticleEntry> findRecent(long accountId, int limit) {
        return namedParameterJdbcTemplate.query(FIND_ALL_SQL, Map.of("accountId", accountId, "limit", limit),
                (resultSet, rowNumber) -> new SavedArticleEntry(resultSet.getLong("article_id"),
                        resultSet.getTimestamp("saved_at").toInstant()));
    }

    /** 통째로 바꾸기 (로그인 합치기 결과, 없는 기사는 빠짐) */
    public void replaceAll(long accountId, List<SavedArticleEntry> savedArticles) {
        namedParameterJdbcTemplate.update("delete from account_saved_article where account_id = :accountId",
                Map.of("accountId", accountId));
        MapSqlParameterSource[] batchParameters = savedArticles.stream()
                .map(savedArticle -> new MapSqlParameterSource()
                        .addValue("accountId", accountId).addValue("articleId", savedArticle.articleId())
                        .addValue("savedAt", Timestamp.from(savedArticle.savedAt())))
                .toArray(MapSqlParameterSource[]::new);
        namedParameterJdbcTemplate.batchUpdate(INSERT_IF_ARTICLE_EXISTS_SQL, batchParameters);
    }
}
