package kr.suhsaechan.secbrief.application.health.server;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.operatoralert.ControlTowerOperatorAlertChannel;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertLevel;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertMessage;
import kr.suhsaechan.secbrief.application.operatoralert.OperatorAlertNotifier;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * DB 연결 감시 (#293): 확인 질의 연속 3회 실패 > 관제소로 바로 알림 > 다시 성공하면 회복 알림
 * 감지 기록·알림 기록이 DB 에 있어 이 감시만 메모리 상태로 동작 (다시 띄우면 0부터)
 */
@Slf4j
@Component
public class DatabaseConnectionWatch {

    static final int CONSECUTIVE_FAILURE_THRESHOLD = 3;
    private static final String PING_QUERY = "select 1";
    // 알림 본문의 처음 실패 시각 (장애마다 내용이 달라 관제소 중복 제거에 걸리지 않음)
    private static final DateTimeFormatter FAILED_AT_FORMAT =
            DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(SeoulCalendar.SEOUL);

    private final JdbcTemplate jdbcTemplate;
    private final ControlTowerOperatorAlertChannel controlTowerOperatorAlertChannel;
    private final SystemConfigService systemConfigService;
    private final Clock clock;
    // 주기 작업 스레드만 씀 (fixedDelay 라 겹치지 않음)
    private int consecutiveFailureCount;
    private Instant firstFailedAt;
    private boolean isFailureAlerted;
    // 마지막으로 읽은 운영자 알림 켜기 값 (DB 가 끊기면 설정을 못 읽음)
    private boolean isOperatorAlertEnabled = true;

    public DatabaseConnectionWatch(JdbcTemplate jdbcTemplate, ControlTowerOperatorAlertChannel controlTowerOperatorAlertChannel,
                                   SystemConfigService systemConfigService, Clock clock) {
        this.jdbcTemplate = jdbcTemplate;
        this.controlTowerOperatorAlertChannel = controlTowerOperatorAlertChannel;
        this.systemConfigService = systemConfigService;
        this.clock = clock;
    }

    public void checkConnection() {
        try {
            jdbcTemplate.queryForObject(PING_QUERY, Integer.class);
        } catch (RuntimeException exception) {
            onFailure(exception);
            return;
        }
        onSuccess();
    }

    // 실패 누적 > 기준에 닿으면 알림 1번 (전달 실패면 다음 확인 때 다시)
    private void onFailure(RuntimeException exception) {
        if (consecutiveFailureCount == 0) {
            firstFailedAt = clock.instant();
        }
        consecutiveFailureCount++;
        log.warn("[database watch] failed 503 : consecutive={}, cause={}", consecutiveFailureCount,
                exception.getClass().getSimpleName());
        if (consecutiveFailureCount >= CONSECUTIVE_FAILURE_THRESHOLD && !isFailureAlerted && isOperatorAlertEnabled) {
            isFailureAlerted = send("DB 연결 실패", "DB 연결이 " + consecutiveFailureCount + "회 연속 실패했어요 (처음 실패 "
                    + FAILED_AT_FORMAT.format(firstFailedAt) + ").", OperatorAlertLevel.CRITICAL, null);
        }
    }

    // 회복 알림은 실패 알림을 보낸 장애에만
    private void onSuccess() {
        consecutiveFailureCount = 0;
        refreshOperatorAlertEnabled();
        if (isFailureAlerted && send("DB 연결 회복", "DB 연결이 회복됐어요 (처음 실패 " + FAILED_AT_FORMAT.format(firstFailedAt) + ").",
                OperatorAlertLevel.INFO, 0)) {
            isFailureAlerted = false;
        }
    }

    private void refreshOperatorAlertEnabled() {
        try {
            isOperatorAlertEnabled = systemConfigService.getBoolean(ConfigKey.OPERATOR_ALERT_ENABLED);
        } catch (RuntimeException exception) {
            log.warn("[database watch] setting read failed : cause={}", exception.getClass().getSimpleName());
        }
    }

    // openCount: 회복 알림에만 (DB 감시는 대상이 하나라 0), 실패 알림은 null
    private boolean send(String title, String body, OperatorAlertLevel level, Integer openCount) {
        boolean isDelivered = controlTowerOperatorAlertChannel.deliver(
                new OperatorAlertMessage(title, body, OperatorAlertNotifier.OPEN_PATH, 1, level, openCount))
                .successCount() > 0;
        log.info("[database watch] alert : level={}, isDelivered={}", level, isDelivered);
        return isDelivered;
    }
}
