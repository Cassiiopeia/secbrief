package kr.suhsaechan.secbrief.advisory.collector;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * NVD 요청 간격 1개를 수집기·변경 추적이 함께 씀 (키 없는 한도 30초당 5회를 두 작업이 나눠 씀)
 */
@Configuration
public class NvdApiConfig {

    @Bean
    public NvdRequestThrottle nvdRequestThrottle(Clock clock) {
        return new NvdRequestThrottle(clock, Thread::sleep);
    }
}
