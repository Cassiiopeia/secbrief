package kr.suhsaechan.secbrief.application.admin.health;

/**
 * 감시 항목 안내 1행: code, 이름, 기준값 설정 이름·지금 기본값 (설정 화면에서 바꿈), 운영자 알림 대상 여부
 */
public record AdminHealthMonitorRow(String monitorCode, String monitorLabel, String thresholdLabel, String defaultThresholdText,
                                    boolean isOperatorAlertTarget) {
}
