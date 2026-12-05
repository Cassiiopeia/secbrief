package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorFlushService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 서버 오류 저장 틱(1분)과 보관 기간 지난 행 삭제(1시간)
 * secbrief.error-watch.flush-enabled=false 면 빈을 만들지 않음 (테스트)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.error-watch.flush-enabled", havingValue = "true", matchIfMissing = true)
public class ServerErrorFlushScheduler {

    private final ServerErrorFlushService serverErrorFlushService;

    @Scheduled(fixedDelayString = "${secbrief.error-watch.flush-tick-milliseconds}",
            initialDelayString = "${secbrief.error-watch.flush-tick-milliseconds}")
    public void flushServerErrors() {
        serverErrorFlushService.flush();
    }

    @Scheduled(fixedDelayString = "${secbrief.error-watch.cleanup-tick-milliseconds}",
            initialDelayString = "${secbrief.error-watch.cleanup-tick-milliseconds}")
    public void deleteExpiredServerErrors() {
        serverErrorFlushService.deleteExpired();
    }
}
