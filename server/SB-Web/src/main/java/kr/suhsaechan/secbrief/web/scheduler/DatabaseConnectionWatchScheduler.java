package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.health.server.DatabaseConnectionWatch;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * DB 연결 확인 틱 (1분, #293): 이상 감지를 끈 환경(secbrief.health.enabled=false)에서는 빈을 만들지 않음
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.health.enabled", havingValue = "true", matchIfMissing = true)
public class DatabaseConnectionWatchScheduler {

    private final DatabaseConnectionWatch databaseConnectionWatch;

    @Scheduled(fixedDelayString = "${secbrief.health.database-tick-milliseconds}",
            initialDelayString = "${secbrief.health.database-tick-milliseconds}")
    public void checkDatabaseConnection() {
        databaseConnectionWatch.checkConnection();
    }
}
