package kr.suhsaechan.secbrief.member.reaction;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 기사 좋아요 (article_like): 누르기(이미 있으면 그대로)·풀기·기사별 수·누른 기사 찾기·설치 행 > 계정 행 옮기기
 * 주인 열은 ArticleLikeOwner 하나로 고름 (account_id 또는 installation_id_hash)
 */
@Repository
@RequiredArgsConstructor
public class ArticleLikeRepository {

    private static final String ACCOUNT_OWNER_CONDITION = "account_id = :accountId";
    private static final String INSTALLATION_OWNER_CONDITION = "installation_id_hash = :installationIdHash";

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 누르기 (부분 유일 색인 충돌 = 이미 누름 > 그대로) */
    public void addIfAbsent(long articleId, ArticleLikeOwner owner, Instant now) {
        namedParameterJdbcTemplate.update("""
                insert into article_like (article_id, account_id, installation_id_hash, created_at)
                values (:articleId, :accountId, :installationIdHash, :createdAt)
                on conflict do nothing
                """, toOwnerParameters(owner).addValue("articleId", articleId).addValue("createdAt", Timestamp.from(now)));
    }

    public void remove(long articleId, ArticleLikeOwner owner) {
        namedParameterJdbcTemplate.update("delete from article_like where article_id = :articleId and "
                + toOwnerCondition(owner), toOwnerParameters(owner).addValue("articleId", articleId));
    }

    public long countByArticleId(long articleId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from article_like where article_id = :articleId",
                new MapSqlParameterSource("articleId", articleId), Long.class);
        return count == null ? 0 : count;
    }

    /** 주어진 기사 중 이 주인이 누른 기사 번호 */
    public List<Long> findLikedArticleIds(ArticleLikeOwner owner, Collection<Long> articleIds) {
        if (articleIds.isEmpty()) {
            return List.of();
        }
        return namedParameterJdbcTemplate.queryForList("select article_id from article_like where article_id in (:articleIds) and "
                + toOwnerCondition(owner), toOwnerParameters(owner).addValue("articleIds", articleIds), Long.class);
    }

    /**
     * 로그인 합치기: 이 설치의 좋아요를 계정 행으로 옮김 (같은 기사는 1개, 누른 시각 유지) > 옮긴 설치 행 수
     */
    public int moveInstallationLikesToAccount(String installationIdHash, long accountId) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
                .addValue("installationIdHash", installationIdHash).addValue("accountId", accountId);
        namedParameterJdbcTemplate.update("""
                insert into article_like (article_id, account_id, created_at)
                select article_id, :accountId, created_at from article_like where installation_id_hash = :installationIdHash
                on conflict do nothing
                """, parameters);
        return namedParameterJdbcTemplate.update(
                "delete from article_like where installation_id_hash = :installationIdHash", parameters);
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from article_like where account_id = :accountId",
                new MapSqlParameterSource("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }

    private static String toOwnerCondition(ArticleLikeOwner owner) {
        return owner.isAccount() ? ACCOUNT_OWNER_CONDITION : INSTALLATION_OWNER_CONDITION;
    }

    private static MapSqlParameterSource toOwnerParameters(ArticleLikeOwner owner) {
        return new MapSqlParameterSource()
                .addValue("accountId", owner.accountId())
                .addValue("installationIdHash", owner.installationIdHash());
    }
}
