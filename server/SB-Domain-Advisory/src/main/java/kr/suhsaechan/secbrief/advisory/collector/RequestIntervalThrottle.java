package kr.suhsaechan.secbrief.advisory.collector;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;

/**
 * 출처 요청 간격 유지: 직전 요청 후 최소 간격이 안 지났으면 남은 시간만큼 대기
 * 한 출처 API 를 부르는 수집기가 공유 (NVD, Crossref)
 */
public class RequestIntervalThrottle {

    private final Duration minimumRequestInterval;
    private final Clock clock;
    private final Sleeper sleeper;
    // 직전 요청 시각 (요청한 적 없으면 null)
    private Instant lastRequestedAt;

    public RequestIntervalThrottle(Duration minimumRequestInterval, Clock clock, Sleeper sleeper) {
        this.minimumRequestInterval = minimumRequestInterval;
        this.clock = clock;
        this.sleeper = sleeper;
    }

    /**
     * 요청 차례 대기 > 요청 시각 기록 (대기 중 인터럽트는 EXTERNAL_API_ERROR)
     */
    public synchronized void awaitTurn() {
        Instant now = clock.instant();
        if (lastRequestedAt != null) {
            Duration remaining = Duration.between(now, lastRequestedAt.plus(minimumRequestInterval));
            if (remaining.isPositive()) {
                sleepFor(remaining);
                now = now.plus(remaining);
            }
        }
        lastRequestedAt = now;
    }

    /**
     * 실패한 요청을 다시 보내기 전 추가 대기 (대기 중 인터럽트는 EXTERNAL_API_ERROR)
     */
    public void backOff(Duration delay) {
        sleepFor(delay);
    }

    private void sleepFor(Duration duration) {
        try {
            sleeper.sleep(duration);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new CustomException(ErrorCode.EXTERNAL_API_ERROR, "interrupted while waiting request interval");
        }
    }

    /**
     * 대기 방법 (운영: Thread.sleep, 테스트: 기록만)
     */
    @FunctionalInterface
    public interface Sleeper {
        void sleep(Duration duration) throws InterruptedException;
    }
}
