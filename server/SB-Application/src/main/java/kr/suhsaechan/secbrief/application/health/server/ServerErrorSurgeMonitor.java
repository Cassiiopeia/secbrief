package kr.suhsaechan.secbrief.application.health.server;

import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 서버 ERROR 로그 급증 (SERVER_ERROR_SURGE, #267)
 */
@Component
public class ServerErrorSurgeMonitor extends ServerErrorCountMonitor {

    public static final String MONITOR_CODE = "SERVER_ERROR_SURGE";

    public ServerErrorSurgeMonitor(ServerErrorBucketRepository serverErrorBucketRepository) {
        super(serverErrorBucketRepository);
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    // ERROR 로그가 1시간 기준 이상 몰림: 밤에도 바로
    @Override
    public boolean isNightAlertTarget(String targetLabel) {
        return true;
    }

    @Override
    public String monitorLabel() {
        return "서버 오류 로그 급증";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_SERVER_ERROR_COUNT;
    }

    @Override
    ServerErrorKind errorKind() {
        return ServerErrorKind.ERROR_LOG;
    }

    @Override
    String targetKey() {
        return "SERVER_ERROR_LOG";
    }

    @Override
    String targetLabel() {
        return "서버 ERROR 로그";
    }

    @Override
    HealthSeverity severity() {
        return HealthSeverity.WARNING;
    }
}
