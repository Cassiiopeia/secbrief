package kr.suhsaechan.secbrief.advisory.collector;

import java.time.Clock;
import java.time.Duration;

/**
 * NVD 요청 간격 유지: 직전 요청 후 6초가 안 지났으면 남은 시간만큼 대기
 * NVD 키 없는 한도 30초당 5회 > 최소 6초 간격
 */
public class NvdRequestThrottle extends RequestIntervalThrottle {

    public static final Duration MINIMUM_REQUEST_INTERVAL = Duration.ofSeconds(6);

    public NvdRequestThrottle(Clock clock, Sleeper sleeper) {
        super(MINIMUM_REQUEST_INTERVAL, clock, sleeper);
    }
}
