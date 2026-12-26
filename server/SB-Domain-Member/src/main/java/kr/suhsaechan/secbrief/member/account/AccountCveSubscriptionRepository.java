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
 * CVE 변경 알림 구독 (account_cve_subscription): 구독(이미 있으면 그대로)·해제·개수·목록·알림 후보·알림 표시
 * 새 변경 = 구독 때(또는 마지막 알림 때) 번호보다 큰 article_change (첫 채우기·브리핑 다시 씀 제외)
 */
@Repository
@RequiredArgsConstructor
public class AccountCveSubscriptionRepository {

    // 변경 종류 중 알림에서 빼는 것: 내부 처리 (브리핑 다시 씀)
    private static final String EXCLUDED_CHANGE_KIND = "BRIEF_REWRITTEN";

    // 그 CVE 의 기사가 있을 때만 구독, 시작 번호 = 지금까지의 최대 변경 번호
    private static final String INSERT_IF_ARTICLE_EXISTS_SQL = """
            insert into account_cve_subscription (account_id, cve_id, subscribed_at, last_alerted_change_id)
            select :accountId, a.cve_id, :subscribedAt, coalesce((select max(id) from article_change), 0)
              from article a where a.cve_id = :cveId
            on conflict (account_id, cve_id) do nothing
            """;
    private static final String FIND_ROWS_SQL = """
            select s.cve_id, a.id as article_id, s.subscribed_at,
                   (select max(c.detected_at) from article_change c
                     where c.article_id = a.id and not c.is_backfill and c.change_kind <> :excludedChangeKind) as last_changed_at
              from account_cve_subscription s
              join article a on a.cve_id = s.cve_id
             where s.account_id = :accountId
             order by s.subscribed_at desc, s.cve_id
            """;
    // 알림 대상: 기기가 연결된 계정의 구독 중 새 변경이 있는 것
    private static final String FIND_ALERT_CANDIDATES_SQL = """
            select s.account_id, s.cve_id, a.id as article_id, count(c.id) as change_count,
                   s.last_alerted_change_id, max(c.id) as latest_change_id
              from account_cve_subscription s
              join article a on a.cve_id = s.cve_id
              join article_change c on c.article_id = a.id and not c.is_backfill
                   and c.change_kind <> :excludedChangeKind and c.id > s.last_alerted_change_id
                   and c.detected_at >= :detectedAfter
             where exists (select 1 from push_device d where d.account_id = s.account_id)
             group by s.account_id, s.cve_id, a.id, s.last_alerted_change_id
             order by s.account_id, s.cve_id
             limit :maximumCount
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 구독 (이미 있으면 그대로, 기사가 없으면 넣지 않음) */
    public void subscribeIfArticleExists(long accountId, String cveId, Instant subscribedAt) {
        namedParameterJdbcTemplate.update(INSERT_IF_ARTICLE_EXISTS_SQL, new MapSqlParameterSource()
                .addValue("accountId", accountId).addValue("cveId", cveId)
                .addValue("subscribedAt", Timestamp.from(subscribedAt)));
    }

    public boolean existsArticle(String cveId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(
                "select exists (select 1 from article where cve_id = :cveId)", Map.of("cveId", cveId), Boolean.class));
    }

    /** CVE 의 기사 번호 (구독하려면 있어야 함, 없으면 0) */
    public long findArticleId(String cveId) {
        List<Long> articleIds = namedParameterJdbcTemplate.queryForList(
                "select id from article where cve_id = :cveId", Map.of("cveId", cveId), Long.class);
        return articleIds.isEmpty() ? 0 : articleIds.get(0);
    }

    public boolean isSubscribed(long accountId, String cveId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(
                "select exists (select 1 from account_cve_subscription where account_id = :accountId and cve_id = :cveId)",
                Map.of("accountId", accountId, "cveId", cveId), Boolean.class));
    }

    public void delete(long accountId, String cveId) {
        namedParameterJdbcTemplate.update(
                "delete from account_cve_subscription where account_id = :accountId and cve_id = :cveId",
                Map.of("accountId", accountId, "cveId", cveId));
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from account_cve_subscription where account_id = :accountId",
                Map.of("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }

    /** 최근에 구독한 순 */
    public List<CveSubscriptionRow> findRows(long accountId) {
        return namedParameterJdbcTemplate.query(FIND_ROWS_SQL,
                Map.of("accountId", accountId, "excludedChangeKind", EXCLUDED_CHANGE_KIND),
                (resultSet, rowNumber) -> {
                    Timestamp lastChangedAt = resultSet.getTimestamp("last_changed_at");
                    return new CveSubscriptionRow(resultSet.getString("cve_id"), resultSet.getLong("article_id"),
                            resultSet.getTimestamp("subscribed_at").toInstant(),
                            lastChangedAt == null ? null : lastChangedAt.toInstant());
                });
    }

    /** detectedAfter: 그 전에 감지한 변화는 알리지 않음 (기기가 늦게 생긴 계정에 옛 변화가 몰리지 않게) */
    public List<CveChangeAlertCandidate> findAlertCandidates(Instant detectedAfter, int maximumCount) {
        return namedParameterJdbcTemplate.query(FIND_ALERT_CANDIDATES_SQL,
                Map.of("excludedChangeKind", EXCLUDED_CHANGE_KIND, "detectedAfter", Timestamp.from(detectedAfter),
                        "maximumCount", maximumCount),
                (resultSet, rowNumber) -> new CveChangeAlertCandidate(resultSet.getLong("account_id"),
                        resultSet.getString("cve_id"), resultSet.getLong("article_id"), resultSet.getInt("change_count"),
                        resultSet.getLong("last_alerted_change_id"), resultSet.getLong("latest_change_id")));
    }

    /** 알린 변경 번호까지 알림 처리 (그 번호 이하는 다시 알리지 않음) */
    public void markAlerted(long accountId, String cveId, long alertedChangeId) {
        namedParameterJdbcTemplate.update("""
                update account_cve_subscription set last_alerted_change_id = greatest(last_alerted_change_id, :alertedChangeId)
                 where account_id = :accountId and cve_id = :cveId
                """, new MapSqlParameterSource().addValue("accountId", accountId).addValue("cveId", cveId)
                .addValue("alertedChangeId", alertedChangeId));
    }
}
