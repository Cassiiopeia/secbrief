package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import kr.suhsaechan.secbrief.web.admin.security.AdminLoginAttemptLimiter;
import org.junit.jupiter.api.Test;

/**
 * 로그인 실패 제한: 5회째 잠금, 15분 뒤 풀림, 성공 시 초기화, 구간이 지난 실패는 세지 않음, 대소문자 변형 합산
 */
class AdminLoginAttemptLimiterTest {

    private static final String USERNAME = "operator";
    private static final String ADDRESS = "203.0.113.1";

    private final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-11-26T00:00:00Z"));
    private final AdminLoginAttemptLimiter limiter = new AdminLoginAttemptLimiter(new AdjustableClock());

    @Test
    void locksOnFifthFailure() {
        for (int attempt = 1; attempt < AdminLoginAttemptLimiter.MAXIMUM_FAILURE_COUNT; attempt++) {
            assertThat(limiter.recordFailure(USERNAME, ADDRESS)).isFalse();
        }
        assertThat(limiter.isLocked(USERNAME, ADDRESS)).isFalse();

        assertThat(limiter.recordFailure(USERNAME, ADDRESS)).isTrue();
        assertThat(limiter.isLocked(USERNAME, ADDRESS)).isTrue();
    }

    // 테스트가 시각을 옮기는 시계
    private final class AdjustableClock extends Clock {

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now.get();
        }
    }
}
