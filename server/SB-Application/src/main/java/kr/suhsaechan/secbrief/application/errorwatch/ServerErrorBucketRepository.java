package kr.suhsaechan.secbrief.application.errorwatch;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 서버 오류 묶음 저장·조회 (server_error_bucket): 건수 더하기, 기간 합계, 많이 난 순 목록, 오래된 행 삭제
 */
@Repository
@RequiredArgsConstructor
public class ServerErrorBucketRepository {

    // Blue-Green 두 서버가 같은 칸에 더해도 합쳐지게 더하기
    private static final String ADD_ERROR_COUNT_SQL = """
            insert into server_error_bucket (bucket_started_at, kind, origin, summary, error_count)
            values (:bucketStartedAt, :kind, :origin, :summary, :delta)
            on conflict (bucket_started_at, kind, origin, summary)
            do update set error_count = server_error_bucket.error_count + excluded.error_count
            """;
    private static final String SUM_SINCE_SQL = """
            select coalesce(sum(error_count), 0) from server_error_bucket
            where kind = :kind and bucket_started_at >= :from
            """;
    private static final String TOP_SINCE_SQL = """
            select kind, origin, summary, sum(error_count) as total_count, max(bucket_started_at) as last_seen_at
            from server_error_bucket
            where bucket_started_at >= :from
            group by kind, origin, summary
            order by total_count desc, last_seen_at desc
            limit :limit
            """;
    private static final String DELETE_BEFORE_SQL = "delete from server_error_bucket where bucket_started_at < :before";

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public void addErrorCount(ServerErrorKey key, long delta) {
        namedParameterJdbcTemplate.update(ADD_ERROR_COUNT_SQL, Map.of(
                "bucketStartedAt", Timestamp.from(key.bucketStartedAt()),
                "kind", key.kind().name(),
                "origin", key.origin(),
                "summary", key.summary(),
                "delta", delta));
    }

    public long sumSince(ServerErrorKind kind, Instant from) {
        Long total = namedParameterJdbcTemplate.queryForObject(SUM_SINCE_SQL,
                Map.of("kind", kind.name(), "from", Timestamp.from(from)), Long.class);
        return total == null ? 0 : total;
    }

    public List<ServerErrorSummaryRow> findTopSince(Instant from, int limit) {
        return namedParameterJdbcTemplate.query(TOP_SINCE_SQL, Map.of("from", Timestamp.from(from), "limit", limit),
                (resultSet, rowNumber) -> new ServerErrorSummaryRow(
                        ServerErrorKind.valueOf(resultSet.getString("kind")),
                        resultSet.getString("origin"),
                        resultSet.getString("summary"),
                        resultSet.getLong("total_count"),
                        resultSet.getTimestamp("last_seen_at").toInstant()));
    }

    public int deleteBefore(Instant before) {
        return namedParameterJdbcTemplate.update(DELETE_BEFORE_SQL, Map.of("before", Timestamp.from(before)));
    }
}
