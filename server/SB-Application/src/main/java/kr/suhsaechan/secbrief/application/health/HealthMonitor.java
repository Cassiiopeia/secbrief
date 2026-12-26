package kr.suhsaechan.secbrief.application.health;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.common.config.ConfigKey;

/**
 * 감시 항목 1종 (#167): 대상마다 지금 이상인지 판정해 결과 목록을 돌려줌
 * 감지 기록·쿨다운·운영자 알림은 공통 틀(HealthCheckRunner), 운영자 처리는 공통 검토 큐가 맡음. 새 감시는 이 인터페이스의 빈 하나로 더함
 * 결과에 없는 대상은 정상으로 봄 (감시를 끈 대상·꺼진 출처의 항목은 회복 처리됨)
 */
public interface HealthMonitor {

    /** 바뀌지 않는 code (health_alert.monitor_code, 48자 이내 UPPER_SNAKE) */
    String monitorCode();

    /** 화면·알림 이름 (예: 출처 멈춤) */
    String monitorLabel();

    /** 대상별로 바꿀 수 있는 기준값의 기본값 설정 (값 규칙·범위·설명도 이 설정을 따름, 기준값이 없는 감시는 null) */
    ConfigKey thresholdConfigKey();

    default boolean hasAdjustableThreshold() {
        return thresholdConfigKey() != null;
    }

    /** 운영자 알림 대상인지: false 면 감지 기록·관리자 화면에만 남김 (예측·통계 판정, #293) */
    default boolean isOperatorAlertTarget() {
        return true;
    }

    /** 처음 감지를 밤에도 바로 알릴지 (서버·서비스 전체가 멈춘 신호만, 그 밖은 09시 묶음) */
    default boolean isNightAlertTarget(String targetLabel) {
        return false;
    }

    /** 회복을 모든 채널로 알리는지: 한 번 일어난 사건을 알리는 감시는 false (#296), 그래도 관제소에는 보냄 */
    default boolean isRecoveryAlertTarget() {
        return true;
    }

    /** 회복 뒤 다시 생긴 항목을 직전 알림 때문에 바로 알리지 않을 때인지 (기본: 간격 안) */
    default boolean isRenotificationBlocked(Instant lastNotifiedAt, Instant now, Duration cooldown) {
        return now.isBefore(lastNotifiedAt.plus(cooldown));
    }

    /** 지금 판정: 감시를 끈 대상은 결과에서 빼고, 기준값은 context.thresholdOf 로 읽음 */
    List<HealthCheckResult> check(HealthCheckContext context);

    /** 대상의 관리자 상세 화면 경로 (없으면 null: 목록에 링크 없음) */
    default String findTargetAdminPath(String targetKey) {
        return null;
    }
}
