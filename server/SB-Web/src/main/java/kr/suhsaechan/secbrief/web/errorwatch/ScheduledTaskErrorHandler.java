package kr.suhsaechan.secbrief.web.errorwatch;

import java.util.Arrays;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorCounter;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.ErrorHandler;

/**
 * 주기 작업 공통 실패 처리 (#293): ERROR 로그 1줄 + 스케줄 작업 실패 1건 기록 (다음 틱은 그대로 돎)
 * 스케줄러에서 예외를 잡지 않아야 여기로 옴
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduledTaskErrorHandler implements ErrorHandler {

    private static final String OWN_PACKAGE_PREFIX = "kr.suhsaechan.secbrief";
    private static final String SCHEDULER_CLASS_SUFFIX = "Scheduler";
    private static final String UNKNOWN_ORIGIN = "scheduled task";

    private final ServerErrorCounter serverErrorCounter;

    @Override
    public void handleError(Throwable throwable) {
        String origin = findSchedulerName(throwable);
        // 예외 문구는 남기지 않음 (값이 섞일 수 있음)
        log.error("[scheduled task] failed 500 : task={}, cause={}", origin, throwable.getClass().getSimpleName());
        serverErrorCounter.record(ServerErrorKind.SCHEDULED_TASK, origin, throwable.getClass().getSimpleName());
    }

    // 스택에서 우리 스케줄러 클래스.메서드
    private static String findSchedulerName(Throwable throwable) {
        return Arrays.stream(throwable.getStackTrace())
                .filter(element -> element.getClassName().startsWith(OWN_PACKAGE_PREFIX)
                        && element.getClassName().endsWith(SCHEDULER_CLASS_SUFFIX))
                .findFirst()
                .map(element -> element.getClassName().substring(element.getClassName().lastIndexOf('.') + 1)
                        + "." + element.getMethodName())
                .orElse(UNKNOWN_ORIGIN);
    }
}
