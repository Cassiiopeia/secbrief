package kr.suhsaechan.secbrief.application.admin.health;

import java.time.Instant;
import kr.suhsaechan.secbrief.operation.health.HealthSeverity;

/**
 * 감지 기록 표 1행: 번호, 감시 항목(code·이름), 대상(키·이름·상세 경로), 심각도, 요약·근거, 처음·마지막 감지, 회복, 알림 횟수,
 * 운영자 처리(검토 큐 대상 id·상태 이름·대기 여부)
 */
public record AdminHealthIncidentRow(long id, String monitorCode, String monitorLabel, String targetKey, String targetLabel,
                                     String targetAdminPath, HealthSeverity severity, String summary, String evidence,
                                     Instant firstSeenAt, Instant lastSeenAt, Instant resolvedAt, int notifiedCount,
                                     Long reviewItemId, String reviewStatusLabel, boolean isReviewPending) {

    public boolean isCritical() {
        return severity == HealthSeverity.CRITICAL;
    }

    /** 참고 등급 (조용함 등, 확인할 일 없이 표시만) */
    public boolean isNotice() {
        return severity == HealthSeverity.NOTICE;
    }

    public boolean isActive() {
        return resolvedAt == null;
    }
}
