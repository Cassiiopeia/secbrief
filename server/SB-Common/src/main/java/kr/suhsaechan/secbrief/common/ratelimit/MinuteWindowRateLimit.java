package kr.suhsaechan.secbrief.common.ratelimit;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 분 단위 칸 속도 제한 (메모리): 키당 상한, 서버 전체 상한. 서버 2대면 대마다 따로 셈
 */
public class MinuteWindowRateLimit {

    private final int perKeyMinuteLimit;
    private final int globalMinuteLimit;
    private final Clock clock;
    private final Map<String, AtomicInteger> countByKey = new ConcurrentHashMap<>();
    private final AtomicInteger globalCount = new AtomicInteger();
    // 지금 세는 분 (바뀌면 칸을 비움)
    private volatile Instant currentMinute = Instant.EPOCH;

    public MinuteWindowRateLimit(int perKeyMinuteLimit, int globalMinuteLimit, Clock clock) {
        this.perKeyMinuteLimit = perKeyMinuteLimit;
        this.globalMinuteLimit = globalMinuteLimit;
        this.clock = clock;
    }

    /** 1번 셈 > 넘은 상한 이름 (key minute, global minute), 안 넘었으면 빈 값 */
    public Optional<String> countAndFindExceededLimit(String key) {
        resetWhenMinutePassed();
        int keyCount = countByKey.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
        int totalCount = globalCount.incrementAndGet();
        if (keyCount > perKeyMinuteLimit) {
            return Optional.of("key minute");
        }
        return totalCount > globalMinuteLimit ? Optional.of("global minute") : Optional.empty();
    }

    private void resetWhenMinutePassed() {
        Instant nowMinute = clock.instant().truncatedTo(ChronoUnit.MINUTES);
        if (!nowMinute.equals(currentMinute)) {
            synchronized (this) {
                if (!nowMinute.equals(currentMinute)) {
                    countByKey.clear();
                    globalCount.set(0);
                    currentMinute = nowMinute;
                }
            }
        }
    }
}
