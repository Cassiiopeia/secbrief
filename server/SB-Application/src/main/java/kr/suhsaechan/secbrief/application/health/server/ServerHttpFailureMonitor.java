package kr.suhsaechan.secbrief.application.health.server;

import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 5xx 응답 급증 (SERVER_HTTP_5XX, #267)
 */
@Component
public class ServerHttpFailureMonitor extends ServerErrorCountMonitor {

    public static final String MONITOR_CODE = "SERVER_HTTP_5XX";

    public ServerHttpFailureMonitor(ServerErrorBucketRepository serverErrorBucketRepository) {
        super(serverErrorBucketRepository);
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    // 5xx 가 1시간 기준 이상 몰림: 밤에도 바로
    @Override
    public boolean isNightAlertTarget(String targetLabel) {
        return true;
    }

    @Override
    public String monitorLabel() {
        return "서버 5xx 응답";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_SERVER_HTTP_FAILURE_COUNT;
    }

    @Override
    ServerErrorKind errorKind() {
        return ServerErrorKind.HTTP_5XX;
    }

    @Override
    String targetKey() {
        return "SERVER_HTTP_RESPONSE";
    }

    @Override
    String targetLabel() {
        return "5xx 응답";
    }

    @Override
    HealthSeverity severity() {
        return HealthSeverity.CRITICAL;
    }
}
