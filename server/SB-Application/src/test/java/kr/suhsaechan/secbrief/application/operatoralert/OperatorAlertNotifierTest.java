package kr.suhsaechan.secbrief.application.operatoralert;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.IntStream;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.application.health.HealthMonitorRegistry;
import kr.suhsaechan.secbrief.common.audit.AdminAuditService;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.operation.health.HealthIncident;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 운영자 알림 묶기·과다 방지: 한 시간 상한이면 미룸, 꺼 두면 쉼, 묶음 내용은 심각 먼저 5줄 + 외 N건
 */
class OperatorAlertNotifierTest {

    private static final Instant NOW = Instant.parse("2026-11-29T06:00:00Z");

    private final OperatorAlertDispatchRecorder dispatchRecorder = mock(OperatorAlertDispatchRecorder.class);
    private final OperatorAlertChannel channel = mock(OperatorAlertChannel.class);
    private final SystemConfigService systemConfigService = mock(SystemConfigService.class);
    private OperatorAlertNotifier notifier;

    @BeforeEach
    void setUp() {
        when(systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED)).thenReturn(true);
        when(systemConfigService.getInt(ConfigKey.OPERATOR_ALERT_COOLDOWN_MINUTES)).thenReturn(360);
        when(systemConfigService.getInt(ConfigKey.OPERATOR_ALERT_HOURLY_LIMIT)).thenReturn(6);
        when(channel.deliver(any())).thenReturn(new OperatorAlertDeliveryResult(1, 1, 0));
        notifier = new OperatorAlertNotifier(dispatchRecorder, List.of(channel), new HealthMonitorRegistry(List.of()),
                systemConfigService, mock(AdminAuditService.class), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void hourlyLimitDefersDispatch() {
        when(dispatchRecorder.findDueIncidents(NOW, Duration.ofMinutes(360))).thenReturn(List.of(incident("A", HealthSeverity.WARNING)));
        when(dispatchRecorder.countDispatchesInLastHour(NOW)).thenReturn(6L);

        notifier.notifyDueAlerts(NOW);

        verify(channel, never()).deliver(any());
        verify(dispatchRecorder, never()).recordDispatch(any(), any(), any(), anyCollection(), anyCollection(), anyBoolean());
    }

    @Test
    void disabledSettingSkipsEverything() {
        when(systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED)).thenReturn(false);

        notifier.notifyDueAlerts(NOW);

        verify(dispatchRecorder, never()).findDueIncidents(any(), any());
    }

    @Test
    void bundlesCriticalFirstAndSummarizesOverflow() {
        List<HealthIncident> dueIncidents = new java.util.ArrayList<>(IntStream.rangeClosed(1, 6)
                .mapToObj(index -> incident("출처" + index, HealthSeverity.WARNING)).toList());
        dueIncidents.add(incident("급한 출처", HealthSeverity.CRITICAL));
        when(dispatchRecorder.findDueIncidents(NOW, Duration.ofMinutes(360))).thenReturn(dueIncidents);

        notifier.notifyDueAlerts(NOW);

        var messageCaptor = org.mockito.ArgumentCaptor.forClass(OperatorAlertMessage.class);
        verify(channel).deliver(messageCaptor.capture());
        OperatorAlertMessage message = messageCaptor.getValue();
        assertThat(message.title()).isEqualTo("운영 이상 7건");
        assertThat(message.body().split("\n")).hasSize(6);
        assertThat(message.body()).startsWith("[심각] 급한 출처").endsWith("외 2건");
    }

    @Test
    void displayOnlyIncidentsAndMonitorsAreNeverSent() {
        HealthMonitor displayOnlyMonitor = mock(HealthMonitor.class);
        when(displayOnlyMonitor.monitorCode()).thenReturn("SOURCE_STALLED");
        when(displayOnlyMonitor.isOperatorAlertTarget()).thenReturn(false);
        notifier = new OperatorAlertNotifier(dispatchRecorder, List.of(channel),
                new HealthMonitorRegistry(List.of(displayOnlyMonitor)), systemConfigService, mock(AdminAuditService.class),
                Clock.fixed(NOW, ZoneOffset.UTC));
        HealthIncident rateOnly = HealthIncident.open("SOURCE_COLLECT_FAILING", "B", "B", HealthSeverity.WARNING,
                "드문드문 실패했어요.", "", NOW, null);
        rateOnly.changeOperatorAlertTarget(false);
        when(dispatchRecorder.findDueIncidents(NOW, Duration.ofMinutes(360)))
                .thenReturn(List.of(incident("A", HealthSeverity.WARNING), rateOnly));
        when(dispatchRecorder.findRecoveredIncidents()).thenReturn(List.of(incident("C", HealthSeverity.WARNING)));

        notifier.notifyDueAlerts(NOW);

        verify(channel, never()).deliver(any());
    }

    private static HealthIncident incident(String targetLabel, HealthSeverity severity) {
        return HealthIncident.open("SOURCE_STALLED", targetLabel, targetLabel, severity, "새 글이 없어요.", "", NOW, null);
    }
}
