package kr.suhsaechan.secbrief.operation.health;

/**
 * 감지 항목 상태 4개 (#144 후보 큐와 같은 틀): PENDING 처리 대기, ACKNOWLEDGED 확인함, IGNORED 무시(기간), RESOLVED 회복
 * 회복 전 3개 상태는 종류·대상마다 1개만 (uk_health_alert_active)
 */
public enum HealthAlertStatus {
    PENDING,
    ACKNOWLEDGED,
    IGNORED,
    RESOLVED;

    public boolean isActive() {
        return this != RESOLVED;
    }
}
