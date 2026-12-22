package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.operatoralert.ControlTowerAiCostPushService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 관제소 AI 비용 전송 틱 (5분, 운영만) (#364)
 */
@Component
@Profile("prod")
@RequiredArgsConstructor
public class ControlTowerAiCostPushScheduler {

    private static final long INTERVAL_MILLISECONDS = 300_000;
    private static final long INITIAL_DELAY_MILLISECONDS = 60_000;

    private final ControlTowerAiCostPushService controlTowerAiCostPushService;

    @Scheduled(fixedDelay = INTERVAL_MILLISECONDS, initialDelay = INITIAL_DELAY_MILLISECONDS)
    public void pushAiCost() {
        controlTowerAiCostPushService.push();
    }
}
