package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.health.HealthCheckRunner;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 이상 감지 틱 (10분): 감시 항목 판정 > 감지 항목 상태 반영 > 운영자 알림 (#167)
 * secbrief.health.enabled=false 면 빈을 만들지 않음 (테스트는 HealthCheckRunner 를 직접 부름), 화면 설정 HEALTH_CHECK_ENABLED 로도 쉼
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.health.enabled", havingValue = "true", matchIfMissing = true)
public class HealthCheckScheduler {

    private final HealthCheckRunner healthCheckRunner;

    @Scheduled(fixedDelayString = "${secbrief.health.tick-milliseconds}",
            initialDelayString = "${secbrief.health.initial-delay-milliseconds}")
    public void runHealthChecks() {
        healthCheckRunner.runChecks();
    }
}
