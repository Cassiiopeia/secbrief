package kr.suhsaechan.secbrief.application.health.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import kr.suhsaechan.secbrief.application.operatoralert.ControlTowerOperatorAlertChannel;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertDeliveryResult;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertMessage;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * DB 연결 감시: 연속 3회 실패에 알림 1번, 회복 알림은 보낸 장애에만, 전달 실패면 다시 보냄
 */
class DatabaseConnectionWatchTest {

    private static final OperatorAlertDeliveryResult DELIVERED = new OperatorAlertDeliveryResult(1, 1, 0);
    private static final OperatorAlertDeliveryResult UNDELIVERED = new OperatorAlertDeliveryResult(1, 0, 1);

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final ControlTowerOperatorAlertChannel channel = mock(ControlTowerOperatorAlertChannel.class);
    private final SystemConfigService systemConfigService = mock(SystemConfigService.class);
    private final DatabaseConnectionWatch watch = new DatabaseConnectionWatch(jdbcTemplate, channel, systemConfigService,
            Clock.fixed(Instant.parse("2026-12-05T03:00:00Z"), ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED)).thenReturn(true);
        when(channel.deliver(any())).thenReturn(DELIVERED);
    }

    @Test
    void alertsOnThirdFailureOnceAndRecoversOnce() {
        failQuery();
        watch.checkConnection();
        watch.checkConnection();
        verify(channel, never()).deliver(any());

        watch.checkConnection();
        watch.checkConnection();
        verify(channel, times(1)).deliver(any());

        succeedQuery();
        watch.checkConnection();
        watch.checkConnection();

        ArgumentCaptor<OperatorAlertMessage> messages = ArgumentCaptor.forClass(OperatorAlertMessage.class);
        verify(channel, times(2)).deliver(messages.capture());
        assertThat(messages.getAllValues()).extracting(OperatorAlertMessage::title)
                .containsExactly("DB 연결 실패", "DB 연결 회복");
        assertThat(messages.getAllValues().get(0).body()).contains("3회 연속").contains("12-05 12:00");
    }

    @Test
    void shortFailureSendsNothing() {
        failQuery();
        watch.checkConnection();
        watch.checkConnection();
        succeedQuery();
        watch.checkConnection();

        verify(channel, never()).deliver(any());
    }

    @Test
    void undeliveredAlertIsRetriedAndHasNoRecovery() {
        when(channel.deliver(any())).thenReturn(UNDELIVERED);
        failQuery();
        for (int index = 0; index < 4; index++) {
            watch.checkConnection();
        }
        verify(channel, times(2)).deliver(any());

        succeedQuery();
        watch.checkConnection();

        verify(channel, times(2)).deliver(any());
    }

    private void failQuery() {
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class)))
                .thenThrow(new DataAccessResourceFailureException("down"));
    }

    private void succeedQuery() {
        org.mockito.Mockito.reset(jdbcTemplate);
        when(jdbcTemplate.queryForObject(anyString(), any(Class.class))).thenReturn(1);
    }
}
