package kr.suhsaechan.secbrief.application.admin.account;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.member.account.AccountProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 최근 가입 계정 목록 조회: 가입 순 N개 + 저장·좋아요·읽음 수를 계정 묶음 집계로 한 번에 (건별 조회 없음)
 */
@Component
@RequiredArgsConstructor
public class AdminRecentAccountQuery {

    // 최근 가입 계정 목록 상한
    static final int RECENT_ACCOUNT_LIMIT = 50;

    // 최근 계정 N개를 먼저 고른 뒤 그 계정들만 3개 표에서 묶어 셈
    private static final String RECENT_ACCOUNTS_SQL = """
            with recent as (
                select id, provider, created_at, last_seen_at from account
                 order by created_at desc, id desc limit :limit
            )
            select r.id, r.provider, r.created_at, r.last_seen_at,
                   coalesce(saved.saved_count, 0) as saved_count,
                   coalesce(liked.liked_count, 0) as liked_count,
                   coalesce(read.read_count, 0) as read_count
              from recent r
              left join (select account_id, count(*) as saved_count from account_saved_article
                          where account_id in (select id from recent) group by account_id) saved on saved.account_id = r.id
              left join (select account_id, count(*) as liked_count from article_like
                          where account_id in (select id from recent) group by account_id) liked on liked.account_id = r.id
              left join (select account_id, count(*) as read_count from account_read_article
                          where account_id in (select id from recent) group by account_id) read on read.account_id = r.id
             order by r.created_at desc, r.id desc
            """;

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    /** 최근 가입 순 최대 50개 */
    public List<AdminRecentAccountRow> findRecentAccounts() {
        return namedParameterJdbcTemplate.query(RECENT_ACCOUNTS_SQL, Map.of("limit", RECENT_ACCOUNT_LIMIT),
                (resultSet, rowNumber) -> new AdminRecentAccountRow(resultSet.getLong("id"),
                        AccountProvider.valueOf(resultSet.getString("provider")),
                        resultSet.getTimestamp("created_at").toInstant(),
                        resultSet.getTimestamp("last_seen_at").toInstant(),
                        resultSet.getLong("saved_count"), resultSet.getLong("liked_count"),
                        resultSet.getLong("read_count")));
    }
}
