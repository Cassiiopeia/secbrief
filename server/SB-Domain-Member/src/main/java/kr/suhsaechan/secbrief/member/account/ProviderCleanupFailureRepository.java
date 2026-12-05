package kr.suhsaechan.secbrief.member.account;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 공급자 정리 실패 (provider_cleanup_failure): 기록(같은 uid·작업은 횟수 더함)·목록·1건 조회·삭제
 */
@Repository
@RequiredArgsConstructor
public class ProviderCleanupFailureRepository {

    private static final String SELECT = "select id, firebase_uid, task, attempt_count, failed_at from provider_cleanup_failure";
    private static final RowMapper<ProviderCleanupFailure> ROW_MAPPER = (resultSet, rowNumber) -> new ProviderCleanupFailure(
            resultSet.getLong("id"), resultSet.getString("firebase_uid"),
            ProviderCleanupTask.valueOf(resultSet.getString("task")), resultSet.getInt("attempt_count"),
            resultSet.getTimestamp("failed_at").toInstant());

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public void record(String firebaseUid, ProviderCleanupTask task, int attemptCount, Instant now) {
        namedParameterJdbcTemplate.update("""
                insert into provider_cleanup_failure (firebase_uid, task, attempt_count, failed_at)
                values (:firebaseUid, :task, :attemptCount, :failedAt)
                on conflict (firebase_uid, task) do update
                set attempt_count = provider_cleanup_failure.attempt_count + excluded.attempt_count,
                    failed_at = excluded.failed_at
                """, new MapSqlParameterSource().addValue("firebaseUid", firebaseUid).addValue("task", task.name())
                .addValue("attemptCount", attemptCount).addValue("failedAt", Timestamp.from(now)));
    }

    public List<ProviderCleanupFailure> findRecent(int limit) {
        return namedParameterJdbcTemplate.query(SELECT + " order by failed_at desc, id desc limit :limit",
                new MapSqlParameterSource("limit", limit), ROW_MAPPER);
    }

    public Optional<ProviderCleanupFailure> findById(long id) {
        return namedParameterJdbcTemplate.query(SELECT + " where id = :id", new MapSqlParameterSource("id", id), ROW_MAPPER)
                .stream().findFirst();
    }

    public void deleteById(long id) {
        namedParameterJdbcTemplate.update("delete from provider_cleanup_failure where id = :id", new MapSqlParameterSource("id", id));
    }
}
