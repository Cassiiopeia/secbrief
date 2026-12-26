package kr.suhsaechan.secbrief.application.health.server;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorBucketRepository;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorKind;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorLogSummary;
import kr.suhsaechan.secbrief.application.errorwatch.ServerErrorSummaryRow;
import kr.suhsaechan.secbrief.application.health.HealthCheckContext;
import kr.suhsaechan.secbrief.application.health.HealthCheckResult;
import kr.suhsaechan.secbrief.application.health.HealthMonitor;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 서버 오류 종류별 발생 (SERVER_ERROR_OCCURRED, #296): ERROR 로그 1줄·5xx 1건부터 종류마다 알림, 회복은 관제소에만 (폰 알림 없음)
 * 묶음 2가지: ERROR 로그는 예외 + 발생 위치, 5xx 는 메서드 + 상태 코드 + 경로 틀. 같은 종류가 간격(6시간) 안에 다시 생기면 바로 알리지 않음
 */
@Component
@RequiredArgsConstructor
public class ServerErrorOccurrenceMonitor implements HealthMonitor {

    public static final String MONITOR_CODE = "SERVER_ERROR_OCCURRED";
    // 5xx 대상 이름은 "메서드 상태 경로" (예: GET 503 /actuator/health)
    private static final String UNAVAILABLE_HEALTH_CHECK_SUFFIX = " 503 /actuator/health";
    // 10분 구간 시작 시각 기준이라 실제로는 최근 20~30분 (판정 틱 10분 사이에 빠지는 구간 없음)
    static final Duration CHECK_WINDOW = Duration.ofMinutes(30);
    // 판정 1번에 다루는 종류 수 상한 (많이 난 순, 폭주 때 감지 기록 보호)
    static final int MAXIMUM_ERROR_GROUP_COUNT = 20;
    private static final String TARGET_ADMIN_PATH = "/admin/health";

    private final ServerErrorBucketRepository serverErrorBucketRepository;

    @Override
    public String monitorCode() {
        return MONITOR_CODE;
    }

    // 오류 1건씩은 밤에 미루고, 상태 확인 주소의 503(서버 응답 불가)만 바로
    @Override
    public boolean isNightAlertTarget(String targetLabel) {
        return targetLabel.endsWith(UNAVAILABLE_HEALTH_CHECK_SUFFIX);
    }

    @Override
    public String monitorLabel() {
        return "서버 오류 발생";
    }

    @Override
    public ConfigKey thresholdConfigKey() {
        return null;
    }

    @Override
    public boolean isRecoveryAlertTarget() {
        return false;
    }

    @Override
    public String findTargetAdminPath(String targetKey) {
        return TARGET_ADMIN_PATH;
    }

    @Override
    public List<HealthCheckResult> check(HealthCheckContext context) {
        // 최근 오류 행 > 종류별 합계
        Map<ErrorGroup, Long> errorCountByGroup = serverErrorBucketRepository
                .findTopSince(context.now().minus(CHECK_WINDOW), Integer.MAX_VALUE).stream()
                .filter(row -> row.kind() == ServerErrorKind.ERROR_LOG || row.kind() == ServerErrorKind.HTTP_5XX)
                .collect(Collectors.groupingBy(ServerErrorOccurrenceMonitor::toErrorGroup,
                        Collectors.summingLong(ServerErrorSummaryRow::errorCount)));
        // 많이 난 순 > 감시를 켠 종류만
        return errorCountByGroup.entrySet().stream()
                .sorted(Map.Entry.<ErrorGroup, Long>comparingByValue().reversed()
                        .thenComparing(entry -> entry.getKey().name()))
                .filter(entry -> context.isEnabledFor(entry.getKey().targetKey()))
                .limit(MAXIMUM_ERROR_GROUP_COUNT)
                .map(entry -> toResult(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static ErrorGroup toErrorGroup(ServerErrorSummaryRow row) {
        String name = row.kind() == ServerErrorKind.HTTP_5XX
                ? row.summary() + " " + row.origin()
                : ServerErrorLogSummary.toGroupName(row.origin(), row.summary());
        return new ErrorGroup(row.kind(), name);
    }

    private static HealthCheckResult toResult(ErrorGroup group, long errorCount) {
        boolean isHttpFailure = group.kind() == ServerErrorKind.HTTP_5XX;
        String summary = (isHttpFailure ? "5xx 응답이 " : "서버 오류가 ") + "최근 30분에 " + errorCount + "번 났어요.";
        return HealthCheckResult.abnormal(group.targetKey(), group.name(),
                isHttpFailure ? HealthSeverity.CRITICAL : HealthSeverity.WARNING, summary, group.name());
    }

    /** 오류 종류 1개: 대상 키는 이름의 해시 (이름이 대상 키 길이를 넘을 수 있음) */
    private record ErrorGroup(ServerErrorKind kind, String name) {

        String targetKey() {
            return kind.name() + ":" + UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
        }
    }
}
