package kr.suhsaechan.secbrief.application.errorwatch;

import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 서버 오류 저장: 메모리 카운터 꺼내기 > 칸별 더하기 > 실패한 칸은 되돌림, 보관 기간 지난 행 삭제
 * 실패 로그는 WARN (ERROR 로 남기면 다시 세는 순환)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ServerErrorFlushService {

    private static final Duration RETENTION_PERIOD = Duration.ofDays(14);

    private final ServerErrorCounter serverErrorCounter;
    private final ServerErrorBucketRepository serverErrorBucketRepository;
    private final Clock clock;

    public synchronized void flush() {
        for (Map.Entry<ServerErrorKey, Long> drained : serverErrorCounter.drain().entrySet()) {
            try {
                serverErrorBucketRepository.addErrorCount(drained.getKey(), drained.getValue());
            } catch (RuntimeException exception) {
                serverErrorCounter.restore(drained.getKey(), drained.getValue());
                log.warn("[server error watch] failed 500 : save postponed, cause={}", exception.getClass().getSimpleName());
            }
        }
    }

    public void deleteExpired() {
        serverErrorBucketRepository.deleteBefore(clock.instant().minus(RETENTION_PERIOD));
    }

    // 종료 직전 남은 건수 저장 (실패해도 종료는 계속)
    @PreDestroy
    void flushOnShutdown() {
        try {
            flush();
        } catch (RuntimeException exception) {
            log.warn("[server error watch] failed 500 : shutdown flush, cause={}", exception.getClass().getSimpleName());
        }
    }
}
