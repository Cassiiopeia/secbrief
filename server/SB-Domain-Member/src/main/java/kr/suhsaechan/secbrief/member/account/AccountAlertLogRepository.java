package kr.suhsaechan.secbrief.member.account;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 계정 알림 기록 (#477): 그날 보낸 것 조회, 기록, 전날 넘친 것 조회·처리 표시
 */
@Repository
@RequiredArgsConstructor
public class AccountAlertLogRepository {

    private static final RowMapper<AccountAlertLog> ROW_MAPPER = (resultSet, rowNumber) -> new AccountAlertLog(
            resultSet.getLong("account_id"), resultSet.getString("kind"), resultSet.getString("subject"),
            resultSet.getObject("article_id", Long.class), resultSet.getBoolean("is_exploit_confirmed"));

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public List<AccountAlertLog> findPushed(long accountId, LocalDate alertDate) {
        return namedParameterJdbcTemplate.query("""
                select account_id, kind, subject, article_id, is_exploit_confirmed from account_alert_log
                 where account_id = :accountId and alert_date = :alertDate and is_pushed
                """, Map.of("accountId", accountId, "alertDate", Date.valueOf(alertDate)), ROW_MAPPER);
    }

    public void add(AccountAlertLog log, LocalDate alertDate, boolean isPushed, Instant createdAt) {
        namedParameterJdbcTemplate.update("""
                insert into account_alert_log
                    (account_id, alert_date, kind, subject, article_id, is_exploit_confirmed, is_pushed, created_at)
                values (:accountId, :alertDate, :kind, :subject, :articleId, :isExploitConfirmed, :isPushed, :createdAt)
                """, new MapSqlParameterSource().addValue("accountId", log.accountId())
                .addValue("alertDate", Date.valueOf(alertDate)).addValue("kind", log.kind())
                .addValue("subject", log.subject()).addValue("articleId", log.articleId())
                .addValue("isExploitConfirmed", log.isExploitConfirmed()).addValue("isPushed", isPushed)
                .addValue("createdAt", Timestamp.from(createdAt)));
    }

    /** 그날 넘쳐 아직 묶음에 안 실린 것 (알림 기기가 있는 계정, 악용 확인 먼저, 최근 순) */
    public List<AccountAlertLog> findUndigested(LocalDate alertDate, Collection<String> kinds) {
        return namedParameterJdbcTemplate.query("""
                select l.account_id, l.kind, l.subject, l.article_id, l.is_exploit_confirmed from account_alert_log l
                 where l.alert_date = :alertDate and not l.is_pushed and l.digested_at is null and l.kind in (:kinds)
                   and exists (select 1 from push_device d where d.account_id = l.account_id)
                 order by l.account_id, l.is_exploit_confirmed desc, l.id desc
                """, Map.of("alertDate", Date.valueOf(alertDate), "kinds", kinds), ROW_MAPPER);
    }

    public boolean hasUndigested(long accountId, LocalDate alertDate) {
        return Boolean.TRUE.equals(namedParameterJdbcTemplate.queryForObject("""
                select exists (select 1 from account_alert_log
                                where account_id = :accountId and alert_date = :alertDate and not is_pushed and digested_at is null)
                """, Map.of("accountId", accountId, "alertDate", Date.valueOf(alertDate)), Boolean.class));
    }

    public void markDigested(long accountId, LocalDate alertDate, Instant digestedAt) {
        namedParameterJdbcTemplate.update("""
                update account_alert_log set digested_at = :digestedAt
                 where account_id = :accountId and alert_date = :alertDate and not is_pushed and digested_at is null
                """, Map.of("accountId", accountId, "alertDate", Date.valueOf(alertDate),
                "digestedAt", Timestamp.from(digestedAt)));
    }

    public void deleteBefore(LocalDate alertDate) {
        namedParameterJdbcTemplate.update("delete from account_alert_log where alert_date < :alertDate",
                Map.of("alertDate", Date.valueOf(alertDate)));
    }
}
