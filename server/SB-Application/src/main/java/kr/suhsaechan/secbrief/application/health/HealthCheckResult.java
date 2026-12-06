package kr.suhsaechan.secbrief.application.health;

import kr.suhsaechan.secbrief.operation.health.HealthSeverity;

/**
 * 대상 1곳 판정 결과: 대상 키·이름, 이상 여부, 심각도, 요약(해요체 한 줄), 근거 값 (정상이어도 화면 미리 보기에 씀)
 * isOperatorAlertTarget: 이상이어도 false 면 화면 표시만 (#293)
 */
public record HealthCheckResult(String targetKey, String targetLabel, boolean isAbnormal, HealthSeverity severity,
                                String summary, String evidence, boolean isOperatorAlertTarget) {

    public static HealthCheckResult normal(String targetKey, String targetLabel, String summary, String evidence) {
        return new HealthCheckResult(targetKey, targetLabel, false, null, summary, evidence, false);
    }

    public static HealthCheckResult abnormal(String targetKey, String targetLabel, HealthSeverity severity,
                                             String summary, String evidence) {
        return new HealthCheckResult(targetKey, targetLabel, true, severity, summary, evidence, true);
    }

    /** 참고 등급 (확인할 일·알림 없이 화면에만 보임, 수집이 정상인 조용함 등) */
    public static HealthCheckResult notice(String targetKey, String targetLabel, String summary, String evidence) {
        return abnormalWithoutAlert(targetKey, targetLabel, HealthSeverity.NOTICE, summary, evidence);
    }

    /** 운영자에게 알리지 않는 이상 (관리자 화면 표시만) */
    public static HealthCheckResult abnormalWithoutAlert(String targetKey, String targetLabel, HealthSeverity severity,
                                                         String summary, String evidence) {
        return new HealthCheckResult(targetKey, targetLabel, true, severity, summary, evidence, false);
    }
}
