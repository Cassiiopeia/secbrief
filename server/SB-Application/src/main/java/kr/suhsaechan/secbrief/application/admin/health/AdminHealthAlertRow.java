package kr.suhsaechan.secbrief.application.admin.health;

import java.time.Instant;
import kr.suhsaechan.secbrief.operation.health.HealthAlertStatus;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;

/**
 * 감지 항목 표 1행: 번호, 감시 항목(code·이름), 대상(키·이름·상세 경로), 심각도, 상태, 요약·근거, 처음·마지막 감지, 처리(누가·언제·무시 끝), 회복, 알림 횟수
 * targetAdminPath: 대상 상세 화면 (없으면 null)
 */
public record AdminHealthAlertRow(long id, String monitorCode, String monitorLabel, String targetKey, String targetLabel,
                                  String targetAdminPath, HealthSeverity severity, HealthAlertStatus status, String summary,
                                  String evidence, Instant firstSeenAt, Instant lastSeenAt, String handledBy,
                                  Instant handledAt, Instant mutedUntil, Instant resolvedAt, int notifiedCount) {

    public boolean isCritical() {
        return severity == HealthSeverity.CRITICAL;
    }

    public boolean isActive() {
        return status.isActive();
    }

    /** 상태 이름 (화면 배지) */
    public String statusLabel() {
        return AdminHealthLabels.ofStatus(status);
    }
}
