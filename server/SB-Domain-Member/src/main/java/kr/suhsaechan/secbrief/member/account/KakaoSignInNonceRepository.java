package kr.suhsaechan.secbrief.member.account;

import java.sql.Timestamp;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 카카오 로그인 1회용 값 (kakao_sign_in_nonce, kakao_used_id_token): 저장·소비·만료 정리
 */
@Repository
@RequiredArgsConstructor
public class KakaoSignInNonceRepository {

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public void save(String nonceHash, Instant expiresAt) {
        namedParameterJdbcTemplate.update("insert into kakao_sign_in_nonce (nonce_hash, expires_at) values (:hash, :expiresAt)",
                toParameters(nonceHash, "expiresAt", expiresAt));
    }

    /** 살아 있는 nonce 삭제 > 지웠는지 (동시에 두 번 와도 한 번만 true) */
    public boolean consume(String nonceHash, Instant now) {
        return namedParameterJdbcTemplate.update("delete from kakao_sign_in_nonce where nonce_hash = :hash and expires_at > :now",
                toParameters(nonceHash, "now", now)) == 1;
    }

    /** 교환한 ID 토큰 기록 > 처음 쓰는 토큰인지 */
    public boolean recordUsedIdToken(String tokenHash, Instant expiresAt) {
        return namedParameterJdbcTemplate.update("""
                insert into kakao_used_id_token (token_hash, expires_at) values (:hash, :expiresAt)
                on conflict (token_hash) do nothing
                """, toParameters(tokenHash, "expiresAt", expiresAt)) == 1;
    }

    public void deleteExpired(Instant now) {
        MapSqlParameterSource parameters = new MapSqlParameterSource("now", Timestamp.from(now));
        namedParameterJdbcTemplate.update("delete from kakao_sign_in_nonce where expires_at <= :now", parameters);
        namedParameterJdbcTemplate.update("delete from kakao_used_id_token where expires_at <= :now", parameters);
    }

    private static MapSqlParameterSource toParameters(String hash, String timeName, Instant time) {
        return new MapSqlParameterSource("hash", hash).addValue(timeName, Timestamp.from(time));
    }
}
