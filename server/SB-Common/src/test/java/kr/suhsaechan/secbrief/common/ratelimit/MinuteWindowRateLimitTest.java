package kr.suhsaechan.secbrief.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

/**
 * 분 단위 속도 제한: 키 상한에 걸린 요청은 전체에 안 셈, 키 수가 가득 차면 새 키는 전체 한도만
 */
class MinuteWindowRateLimitTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-05T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void rejectedRequestsOfOneKeyDoNotUseUpGlobalLimit() {
        MinuteWindowRateLimit rateLimit = new MinuteWindowRateLimit(2, 3, CLOCK);
        for (int attempt = 0; attempt < 100; attempt++) {
            rateLimit.countAndFindExceededLimit("noisy");
        }

        assertThat(rateLimit.countAndFindExceededLimit("noisy")).contains("key minute");
        assertThat(rateLimit.countAndFindExceededLimit("quiet")).isEmpty();
        assertThat(rateLimit.countAndFindExceededLimit("late")).contains("global minute");
    }

    @Test
    void appliesOnlyGlobalLimitToNewKeysWhenTrackedKeysAreFull() {
        int trackedKeyCount = MinuteWindowRateLimit.MAXIMUM_TRACKED_KEY_COUNT;
        MinuteWindowRateLimit rateLimit = new MinuteWindowRateLimit(1, trackedKeyCount + 2, CLOCK);
        for (int keyNumber = 0; keyNumber < trackedKeyCount; keyNumber++) {
            rateLimit.countAndFindExceededLimit("key-" + keyNumber);
        }

        assertThat(rateLimit.countAndFindExceededLimit("untracked")).isEmpty();
        assertThat(rateLimit.countAndFindExceededLimit("untracked")).isEmpty();
        assertThat(rateLimit.countAndFindExceededLimit("untracked")).contains("global minute");
        assertThat(rateLimit.countAndFindExceededLimit("key-0")).contains("key minute");
    }
}
