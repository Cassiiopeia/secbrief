package kr.suhsaechan.secbrief.member.account;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.member.constant.CveResponseStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * CVE 대응 기록 (account_cve_response): 상태 남기기(있으면 상태·시각만 바꿈)·지우기·개수·최근 바꾼 순 목록, 관리자용 전체 상태별 합계
 * 목록의 기사 연결: CVE 를 가진 기사 중 가장 최근 게시 (철회 제외, article_cve)
 */
@Repository
@RequiredArgsConstructor
public class AccountCveResponseRepository {

    private static final String UPSERT_SQL = """
            insert into account_cve_response (account_id, cve_id, status, created_at, updated_at)
            values (:accountId, :cveId, :status, :changedAt, :changedAt)
            on conflict (account_id, cve_id) do update set status = excluded.status, updated_at = excluded.updated_at
            """;
    private static final String EXISTS_SQL =
            "select exists (select 1 from account_cve_response where account_id = :accountId and cve_id = :cveId)";
    private static final String FIND_RECENT_SQL = """
            select r.cve_id, r.status, r.updated_at, latest.article_id
              from account_cve_response r
              left join lateral (
                  select a.id as article_id
                    from article_cve c
                    join article a on a.id = c.article_id and a.withdrawn_at is null
                   where c.cve_id = r.cve_id
                   order by a.published_at desc, a.id desc
                   limit 1) latest on true
             where r.account_id = :accountId
             order by r.updated_at desc, r.cve_id
             limit :limit
            """;
    // 관리자 숫자 카드용 (계정 식별값 없이 건수만)
    private static final String COUNT_ALL_BY_STATUS_SQL = """
            select count(*) filter (where status = 'CHECKED') as checked_count,
                   count(*) filter (where status = 'ACTIONED') as actioned_count,
                   count(*) filter (where status = 'NOT_APPLICABLE') as not_applicable_count
              from account_cve_response
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 상태 남기기: 이미 있으면 상태·바꾼 시각만 바꿈 */
    public void upsert(long accountId, String cveId, CveResponseStatus status, Instant changedAt) {
        namedParameterJdbcTemplate.update(UPSERT_SQL, new MapSqlParameterSource()
                .addValue("accountId", accountId).addValue("cveId", cveId)
                .addValue("status", status.name()).addValue("changedAt", Timestamp.from(changedAt)));
    }

    public boolean exists(long accountId, String cveId) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject(EXISTS_SQL,
                Map.of("accountId", accountId, "cveId", cveId), Boolean.class));
    }

    public void delete(long accountId, String cveId) {
        namedParameterJdbcTemplate.update(
                "delete from account_cve_response where account_id = :accountId and cve_id = :cveId",
                Map.of("accountId", accountId, "cveId", cveId));
    }

    public long countByAccountId(long accountId) {
        Long count = namedParameterJdbcTemplate.queryForObject(
                "select count(*) from account_cve_response where account_id = :accountId",
                Map.of("accountId", accountId), Long.class);
        return count == null ? 0 : count;
    }

    /** 최근 바꾼 순 최대 limit 건 */
    public List<CveResponseEntry> findRecent(long accountId, int limit) {
        return namedParameterJdbcTemplate.query(FIND_RECENT_SQL, Map.of("accountId", accountId, "limit", limit),
                (resultSet, rowNumber) -> new CveResponseEntry(resultSet.getString("cve_id"),
                        CveResponseStatus.valueOf(resultSet.getString("status")),
                        resultSet.getTimestamp("updated_at").toInstant(), resultSet.getObject("article_id", Long.class)));
    }

    /** 모든 계정 합계 (관리자 화면) */
    public CveResponseCounts countAllByStatus() {
        return namedParameterJdbcTemplate.queryForObject(COUNT_ALL_BY_STATUS_SQL, Map.of(),
                AccountCveResponseRepository::toCounts);
    }

    private static CveResponseCounts toCounts(ResultSet resultSet, int rowNumber) throws SQLException {
        return new CveResponseCounts(resultSet.getLong("checked_count"), resultSet.getLong("actioned_count"),
                resultSet.getLong("not_applicable_count"));
    }
}
