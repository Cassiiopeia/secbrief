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
 * 감지 항목 1개 (#167): 감시 항목 code + 대상 + 상태 + 처음·마지막 감지 + 처리(확인·무시) + 운영자 알림 시각
 * 상태 흐름: PENDING > (확인) ACKNOWLEDGED / (무시) IGNORED > (기간 끝, 아직 이상) PENDING, 정상이 이어지면 어느 상태든 RESOLVED
 */
@Entity
@Table(name = "health_alert")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HealthAlert extends BaseEntity {

    // health_alert 열 길이 (V0.16.0 과 같은 값)
    public static final int MAXIMUM_TARGET_KEY_LENGTH = 100;
    public static final int MAXIMUM_TARGET_LABEL_LENGTH = 100;
    public static final int MAXIMUM_SUMMARY_LENGTH = 300;
    public static final int MAXIMUM_EVIDENCE_LENGTH = 1000;
    private static final int MAXIMUM_HANDLED_BY_LENGTH = 50;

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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private HealthAlertStatus status;

    @Column(nullable = false, length = MAXIMUM_SUMMARY_LENGTH)
    private String summary;

    @Column(nullable = false, length = MAXIMUM_EVIDENCE_LENGTH)
    private String evidence;

    @Column(nullable = false)
    private Instant firstSeenAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    @Column(length = MAXIMUM_HANDLED_BY_LENGTH)
    private String handledBy;

    private Instant handledAt;

    private Instant mutedUntil;

    private Instant resolvedAt;

    private Instant lastNotifiedAt;

    @Column(nullable = false)
    private int notifiedCount;

    private Instant recoveryNotifiedAt;

    /**
     * 새 감지 (처리 대기)
     * inheritedLastNotifiedAt: 쿨다운 안에 회복했다 다시 감지된 경우 이전 항목의 알림 시각 (깜빡임에 바로 다시 알리지 않게, 없으면 null)
     */
    public static HealthAlert open(String monitorCode, String targetKey, String targetLabel, HealthSeverity severity,
                                   String summary, String evidence, Instant seenAt, Instant inheritedLastNotifiedAt) {
        HealthAlert alert = new HealthAlert();
        alert.monitorCode = monitorCode;
        alert.targetKey = TextTruncation.truncateKeepingSurrogatePairs(targetKey, MAXIMUM_TARGET_KEY_LENGTH);
        alert.status = HealthAlertStatus.PENDING;
        alert.firstSeenAt = seenAt;
        alert.lastNotifiedAt = inheritedLastNotifiedAt;
        alert.refresh(targetLabel, severity, summary, evidence, seenAt);
        return alert;
    }

    /** 아직 이상: 마지막 감지 시각·요약·근거·심각도 갱신 */
    public void refresh(String targetLabel, HealthSeverity severity, String summary, String evidence, Instant seenAt) {
        this.targetLabel = TextTruncation.truncateKeepingSurrogatePairs(targetLabel, MAXIMUM_TARGET_LABEL_LENGTH);
        this.severity = severity;
        this.summary = TextTruncation.truncateKeepingSurrogatePairs(summary, MAXIMUM_SUMMARY_LENGTH);
        this.evidence = TextTruncation.truncateKeepingSurrogatePairs(evidence == null ? "" : evidence, MAXIMUM_EVIDENCE_LENGTH);
        this.lastSeenAt = seenAt;
    }

    /** 확인함: 알림 멈춤, 이상은 계속 추적 */
    public void acknowledge(String adminUsername, Instant handledAt) {
        markHandled(adminUsername, handledAt);
        this.status = HealthAlertStatus.ACKNOWLEDGED;
        this.mutedUntil = null;
    }

    /** 무시: mutedUntil 까지 알림·신호에서 뺌 */
    public void ignore(String adminUsername, Instant handledAt, Instant mutedUntil) {
        markHandled(adminUsername, handledAt);
        this.status = HealthAlertStatus.IGNORED;
        this.mutedUntil = mutedUntil;
    }

    /** 무시 기간이 끝났는데 아직 이상: 다시 처리 대기 (바로 알림 대상) */
    public void reopenAfterMute() {
        this.status = HealthAlertStatus.PENDING;
        this.mutedUntil = null;
        this.lastNotifiedAt = null;
    }

    /** 회복 (정상이 이어짐) */
    public void resolve(Instant resolvedAt) {
        this.status = HealthAlertStatus.RESOLVED;
        this.resolvedAt = resolvedAt;
        this.mutedUntil = null;
    }

    public void markNotified(Instant notifiedAt) {
        this.lastNotifiedAt = notifiedAt;
        this.notifiedCount++;
    }

    public void markRecoveryNotified(Instant notifiedAt) {
        this.recoveryNotifiedAt = notifiedAt;
    }

    public boolean isActive() {
        return status.isActive();
    }

    public boolean isMuteExpired(Instant now) {
        return status == HealthAlertStatus.IGNORED && mutedUntil != null && !now.isBefore(mutedUntil);
    }

    /** 운영자 알림을 보낼 때인지: 처리 대기 + (아직 안 보냄 또는 쿨다운 지남) */
    public boolean isNotificationDue(Instant now, Duration cooldown) {
        return status == HealthAlertStatus.PENDING
                && (lastNotifiedAt == null || !now.isBefore(lastNotifiedAt.plus(cooldown)));
    }

    /** 회복 알림을 보낼 때인지: 알린 적 있는 항목이 회복했는데 회복 알림 전 */
    public boolean isRecoveryNotificationDue() {
        return status == HealthAlertStatus.RESOLVED && notifiedCount > 0 && recoveryNotifiedAt == null;
    }

    private void markHandled(String adminUsername, Instant handledAt) {
        this.handledBy = TextTruncation.truncateKeepingSurrogatePairs(adminUsername, MAXIMUM_HANDLED_BY_LENGTH);
        this.handledAt = handledAt;
    }
}
