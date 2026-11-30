package kr.suhsaechan.secbrief.application.health.sourcechange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import kr.suhsaechan.secbrief.application.admin.sourcechange.AdminSourceChangeService;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthCheckRules;
import kr.suhsaechan.secbrief.application.health.HealthCheckTickCache;
import org.junit.jupiter.api.Test;

/**
 * 원문 변경 추적 감시: #153 판정(마지막 실패·6시간 성공 없음)을 그대로 씀, 실패 코드는 요약에
 */
class SourceChangeTrackingMonitorTest {

    private final AdminSourceChangeService adminSourceChangeService = mock(AdminSourceChangeService.class);
    private final SourceChangeTrackingMonitor monitor = new SourceChangeTrackingMonitor(adminSourceChangeService);
    private final HealthCheckContext context = new HealthCheckContext(Instant.parse("2026-11-29T06:00:00Z"),
            SourceChangeTrackingMonitor.MONITOR_CODE, new HealthCheckRules(Map.of(), monitorCode -> BigDecimal.ZERO),
            new HealthCheckTickCache());

    @Test
    void failingTrackingIsAbnormalWithErrorCode() {
        when(adminSourceChangeService.isNvdTrackingFailing()).thenReturn(true);
        when(adminSourceChangeService.findLastNvdFailureErrorCode()).thenReturn("EXTERNAL_API_ERROR");

        HealthCheckResult judgement = monitor.check(context).get(0);

        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.summary()).contains("EXTERNAL_API_ERROR");
        assertThat(monitor.hasAdjustableThreshold()).isFalse();
    }

    @Test
    void healthyTrackingIsNormal() {
        when(adminSourceChangeService.isNvdTrackingFailing()).thenReturn(false);

        assertThat(monitor.check(context).get(0).isAbnormal()).isFalse();
    }
}
