package kr.suhsaechan.secbrief.operation.health;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 감지 기록 1건 (#167, 이상 1번 = 1행, 감지 원천 데이터): 감시 항목 + 대상 + 처음·마지막 감지 + 회복 + 운영자 알림 시각
 * 운영자 처리(확인·무시)는 공통 검토 큐 review_item (reviewItemId) 이 맡음: 이 행은 처리 상태를 갖지 않음
 */
@Entity
@Table(name = "health_incident")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HealthIncident extends BaseEntity {

    // health_incident 열 길이 (V0.18.3 과 같은 값)
    public static final int MAXIMUM_TARGET_KEY_LENGTH = 100;
    public static final int MAXIMUM_TARGET_LABEL_LENGTH = 100;
    public static final int MAXIMUM_SUMMARY_LENGTH = 300;
    public static final int MAXIMUM_EVIDENCE_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 48)
    private String monitorCode;

    @Column(nullable = false, length = MAXIMUM_TARGET_KEY_LENGTH)
    private String targetKey;

    @Column(nullable = false, length = MAXIMUM_TARGET_LABEL_LENGTH)
    private String targetLabel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private HealthSeverity severity;

    @Column(nullable = false, length = MAXIMUM_SUMMARY_LENGTH)
    private String summary;

    @Column(nullable = false, length = MAXIMUM_EVIDENCE_LENGTH)
    private String evidence;

    @Column(nullable = false)
    private Instant firstSeenAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    private Instant resolvedAt;

    private Long reviewItemId;

    private Instant lastNotifiedAt;

    // 마지막으로 심각 등급으로 알린 시각 (심각도가 오르내릴 때 바로 알림이 반복되지 않게)
    private Instant criticalNotifiedAt;

    @Column(nullable = false)
    private int notifiedCount;

    private Instant recoveryNotifiedAt;

    // 아직 한 번도 알림 묶음에 담기지 않음 (보류·발송 실패), 회복한 뒤에도 남아 다음 묶음에서 1번 알림
    @Column(name = "is_alert_pending", nullable = false)
    private boolean isAlertPending;

    // 운영자 알림을 보낼 판정인지 (false: 관리자 화면 표시만, #293)
    @Column(name = "is_operator_alert_target", nullable = false)
    private boolean isOperatorAlertTarget = true;

    /**
     * 새 감지 (진행 중)
     * inheritedLastNotifiedAt: 쿨다운 안에 회복했다 다시 감지된 경우 이전 기록의 알림 시각 (깜빡임에 바로 다시 알리지 않게, 없으면 null)
     */
    public static HealthIncident open(String monitorCode, String targetKey, String targetLabel, HealthSeverity severity,
                                      String summary, String evidence, Instant seenAt, Instant inheritedLastNotifiedAt) {
        HealthIncident incident = new HealthIncident();
        incident.monitorCode = monitorCode;
        incident.targetKey = TextTruncation.truncateKeepingSurrogatePairs(targetKey, MAXIMUM_TARGET_KEY_LENGTH);
        incident.firstSeenAt = seenAt;
        incident.lastNotifiedAt = inheritedLastNotifiedAt;
        // 직전 알림 시각을 물려받으면 간격 안의 재발이라 대기 대상 아님
        incident.isAlertPending = inheritedLastNotifiedAt == null;
        incident.refresh(targetLabel, severity, summary, evidence, seenAt);
        return incident;
    }

    /** 아직 이상: 마지막 감지 시각·요약·근거·심각도 갱신 */
    public void refresh(String targetLabel, HealthSeverity severity, String summary, String evidence, Instant seenAt) {
        this.targetLabel = TextTruncation.truncateKeepingSurrogatePairs(targetLabel, MAXIMUM_TARGET_LABEL_LENGTH);
        this.severity = severity;
        this.summary = TextTruncation.truncateKeepingSurrogatePairs(summary, MAXIMUM_SUMMARY_LENGTH);
        this.evidence = TextTruncation.truncateKeepingSurrogatePairs(evidence == null ? "" : evidence, MAXIMUM_EVIDENCE_LENGTH);
        this.lastSeenAt = seenAt;
    }

    /** 공통 검토 큐 대상 연결 (처음 감지 때 1번) */
    public void linkReviewItem(long reviewItemId) {
        this.reviewItemId = reviewItemId;
    }

    /** 지금 판정의 알림 대상 여부 반영 */
    public void changeOperatorAlertTarget(boolean isOperatorAlertTarget) {
        this.isOperatorAlertTarget = isOperatorAlertTarget;
    }

    /** 회복 (정상이 이어짐) */
    public void resolve(Instant resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public void markNotified(Instant notifiedAt) {
        this.lastNotifiedAt = notifiedAt;
        this.notifiedCount++;
        this.isAlertPending = false;
        if (severity == HealthSeverity.CRITICAL) {
            this.criticalNotifiedAt = notifiedAt;
        }
    }

    /** 주의 > 심각으로 오른 항목: quietPeriod 안에 심각으로 알린 적이 없으면 다시 바로 알릴 대상 */
    public void requestAlertOnEscalation(Instant now, Duration quietPeriod) {
        if (criticalNotifiedAt == null || !now.isBefore(criticalNotifiedAt.plus(quietPeriod))) {
            this.lastNotifiedAt = null;
        }
    }

    /** 회복 뒤 다시 생긴 항목: 직전 기록의 심각 알림 시각을 물려받음 */
    public void inheritCriticalNotifiedAt(Instant previousCriticalNotifiedAt) {
        this.criticalNotifiedAt = previousCriticalNotifiedAt;
    }

    /** 회복 알림 처리 끝 (보냈거나, 회복 알림이 없는 감시) */
    public void markRecoveryNotified(Instant notifiedAt) {
        this.recoveryNotifiedAt = notifiedAt;
    }

    public boolean isActive() {
        return resolvedAt == null;
    }
}
