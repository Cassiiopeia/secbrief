package kr.suhsaechan.secbrief.common.ratelimit;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 분 단위 칸 속도 제한 (메모리): 키당 상한, 서버 전체 상한. 키 상한에 걸린 요청은 전체에 세지 않음
 * 운영 1대 (Blue-Green 전환 중 잠깐 2대: 그동안은 대마다 따로 셈)
 */
public class MinuteWindowRateLimit {

    // 1분 동안 따로 세는 키 최대 수 (메모리 상한)
    static final int MAXIMUM_TRACKED_KEY_COUNT = 10_000;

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

    /** 1번 셈 > 넘은 상한 이름 (key capacity, key minute, global minute), 안 넘었으면 빈 값 */
    public Optional<String> countAndFindExceededLimit(String key) {
        resetWhenMinutePassed();
        if (!countByKey.containsKey(key) && countByKey.size() >= MAXIMUM_TRACKED_KEY_COUNT) {
            return Optional.of("key capacity");
        }
        if (countByKey.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet() > perKeyMinuteLimit) {
            return Optional.of("key minute");
        }
        return globalCount.incrementAndGet() > globalMinuteLimit ? Optional.of("global minute") : Optional.empty();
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
