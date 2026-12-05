package kr.suhsaechan.secbrief.web.errorwatch;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorFlushService;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorSummaryRow;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthCheckRules;
import kr.suhsaechan.secbrief.application.health.HealthCheckTickCache;
import kr.suhsaechan.secbrief.application.health.server.AiFailureSurgeMonitor;
import kr.suhsaechan.secbrief.application.health.server.CollectAllFailingMonitor;
import kr.suhsaechan.secbrief.application.health.server.ScheduledTaskFailureMonitor;
import kr.suhsaechan.secbrief.application.health.server.ServerErrorSurgeMonitor;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.test.context.ActiveProfiles;

/**
 * 서버 오류 감시 (DB): ERROR 로그 > 묶음 저장(인자 값 없음) > 급증 판정, AI·수집 감시 조회 실행
 */
@SpringBootTest
@ActiveProfiles("test")
class ServerErrorWatchTest extends PostgresContainerTestSupport {

    private static final Logger LOG = LoggerFactory.getLogger(ServerErrorWatchTest.class);

    @Autowired
    private ServerErrorFlushService serverErrorFlushService;
    @Autowired
    private ServerErrorBucketRepository serverErrorBucketRepository;
    @Autowired
    private ServerErrorSurgeMonitor serverErrorSurgeMonitor;
    @Autowired
    private AiFailureSurgeMonitor aiFailureSurgeMonitor;
    @Autowired
    private CollectAllFailingMonitor collectAllFailingMonitor;
    @Autowired
    private ScheduledTaskFailureMonitor scheduledTaskFailureMonitor;
    @Autowired
    private ThreadPoolTaskScheduler taskScheduler;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private Clock clock;

    @Test
    void errorLogsAreSavedWithoutArgumentValuesAndJudged() {
        serverErrorFlushService.flush();
        jdbcTemplate.update("delete from server_error_bucket");

        for (int index = 0; index < 3; index++) {
            LOG.error("[error watch test] failed 500 : token={}", "secret-value-" + index, new IllegalStateException("secret-message"));
        }
        serverErrorFlushService.flush();

        ServerErrorSummaryRow row = serverErrorBucketRepository.findTopSince(clock.instant().minus(Duration.ofHours(1)), 5).get(0);
        assertThat(row.errorCount()).isEqualTo(3);
        assertThat(row.origin()).isEqualTo("ServerErrorWatchTest");
        assertThat(row.summary()).startsWith("IllegalStateException").contains("token={}").doesNotContain("secret");
        assertThat(judge(serverErrorSurgeMonitor, "3").isAbnormal()).isTrue();
        assertThat(judge(serverErrorSurgeMonitor, "4").isAbnormal()).isFalse();
    }

    @Test
    void aiAndCollectMonitorsRunOnEmptyData() {
        assertThat(judge(aiFailureSurgeMonitor, "50").targetKey()).isEqualTo("AI_CALL");
        assertThat(judge(collectAllFailingMonitor, "0").targetKey()).isEqualTo("ALL_SOURCES");
    }

    @Test
    void failedScheduledTaskIsCountedAndAlerted() throws Exception {
        serverErrorFlushService.flush();
        jdbcTemplate.update("delete from server_error_bucket");

        // 실패 처리기가 예외를 받아 future 는 정상 종료
        taskScheduler.schedule(() -> {
            throw new IllegalStateException("secret-message");
        }, Instant.now()).get(5, TimeUnit.SECONDS);
        serverErrorFlushService.flush();

        HealthCheckResult judgement = judge(scheduledTaskFailureMonitor, "1");
        assertThat(judgement.isAbnormal()).isTrue();
        assertThat(judgement.isOperatorAlertTarget()).isTrue();
        assertThat(judgement.evidence()).contains("IllegalStateException").doesNotContain("secret");
    }

    private HealthCheckResult judge(kr.suhsaechan.secbrief.application.health.HealthMonitor monitor, String threshold) {
        // 판정 시각은 방금 저장한 구간이 60분 창에 들어오는 지금
        Instant now = clock.instant();
        return monitor.check(new HealthCheckContext(now, monitor.monitorCode(),
                new HealthCheckRules(Map.of(), monitorCode -> new BigDecimal(threshold)), new HealthCheckTickCache())).get(0);
    }
}
