package kr.suhsaechan.secbrief.application.health.server;

import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import org.springframework.stereotype.Component;

/**
 * 스케줄 작업 실패 (SCHEDULED_TASK_FAILING, #293): 주기 작업이 예외로 끝난 횟수
 */
@Component
public class ScheduledTaskFailureMonitor extends ServerErrorCountMonitor {

    public static final String MONITOR_CODE = "SCHEDULED_TASK_FAILING";

    public ScheduledTaskFailureMonitor(ServerErrorBucketRepository serverErrorBucketRepository) {
        super(serverErrorBucketRepository);
    }

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    @Override
    public String monitorLabel() {
        return "스케줄 작업 실패";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return ConfigKey.HEALTH_SCHEDULED_TASK_FAILURE_COUNT;
    }

    @Override
    ServerErrorKind errorKind() {
        return ServerErrorKind.SCHEDULED_TASK;
    }

    @Override
    String targetKey() {
        return "SCHEDULED_TASK";
    }

    @Override
    String targetLabel() {
        return "스케줄 작업 실패";
    }

    @Override
    HealthSeverity severity() {
        return HealthSeverity.WARNING;
    }
}
