package kr.suhsaechan.secbrief.application.health.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorSummaryRow;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthCheckRules;
import kr.suhsaechan.secbrief.application.health.HealthCheckTickCache;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.junit.jupiter.api.Test;

/**
 * 서버 오류 종류별 발생 판정: 1건부터 이상, 종류 묶음, 주기 작업 제외, 종류 수 상한
 */
class ServerErrorOccurrenceMonitorTest {

    private static final Instant NOW = Instant.parse("2026-12-05T03:00:00Z");

    private final ServerErrorBucketRepository repository = mock(ServerErrorBucketRepository.class);
    private final ServerErrorOccurrenceMonitor monitor = new ServerErrorOccurrenceMonitor(repository);

    @Test
    void reportsEachErrorGroupFromTheFirstOccurrence() {
        givenRows(
                row(ServerErrorKind.ERROR_LOG, "FooService", "IllegalStateException @FooService:42 | save failed", 1),
                row(ServerErrorKind.ERROR_LOG, "BarService", "IllegalStateException @FooService:42 | load failed", 2),
                row(ServerErrorKind.HTTP_5XX, "/api/v1/articles", "GET 500", 1),
                row(ServerErrorKind.SCHEDULED_TASK, "ScheduledTask", "IllegalStateException", 5));

        List<HealthCheckResult> results = check();

        assertThat(results).extracting(HealthCheckResult::targetLabel)
                .containsExactly("IllegalStateException @FooService:42", "GET 500 /api/v1/articles");
        assertThat(results).extracting(HealthCheckResult::severity)
                .containsExactly(HealthSeverity.WARNING, HealthSeverity.CRITICAL);
        assertThat(results.get(0).summary()).isEqualTo("서버 오류가 최근 30분에 3번 났어요.");
        assertThat(results).allMatch(result -> result.isAbnormal() && result.isOperatorAlertTarget()
                && result.targetKey().length() <= HealthIncident.MAXIMUM_TARGET_KEY_LENGTH);
    }

    @Test
    void limitsGroupCountPerCheck() {
        givenRows(IntStream.range(0, 30)
                .mapToObj(index -> row(ServerErrorKind.HTTP_5XX, "/api/" + index, "GET 500", 1))
                .toArray(ServerErrorSummaryRow[]::new));

        assertThat(check()).hasSize(ServerErrorOccurrenceMonitor.MAXIMUM_ERROR_GROUP_COUNT);
    }

    private void givenRows(ServerErrorSummaryRow... rows) {
        when(repository.findTopSince(eq(NOW.minus(ServerErrorOccurrenceMonitor.CHECK_WINDOW)), anyInt()))
                .thenReturn(List.of(rows));
    }

    private static ServerErrorSummaryRow row(ServerErrorKind kind, String origin, String summary, long count) {
        return new ServerErrorSummaryRow(kind, origin, summary, count, NOW);
    }

    private List<HealthCheckResult> check() {
        return monitor.check(new HealthCheckContext(NOW, monitor.monitorCode(),
                new HealthCheckRules(Map.of(), monitorCode -> BigDecimal.ZERO), new HealthCheckTickCache()));
    }
}
