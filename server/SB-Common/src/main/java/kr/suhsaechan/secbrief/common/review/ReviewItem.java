package kr.suhsaechan.secbrief.common.review;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 검토 대상 1개 (모든 검토 큐 공통): 종류 + 대상 키(정규화, 종류 안 유일) + 표기 + 나온 곳 + 상태 + 처리 결과 + 근거 수
 * 새 대상·근거 더하기는 ReviewItemRecorder (원자적 SQL), 상태 바꾸기는 ReviewQueueService 만
 */
@Entity
@Table(name = "review_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewItem extends BaseEntity {

    // 대상 키·표기·결과 대상 최대 길이 (review_item 열)
    public static final int MAXIMUM_TARGET_KEY_LENGTH = 120;
    public static final int MAXIMUM_DISPLAY_NAME_LENGTH = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 40)
    private String kindCode;

    @Column(nullable = false, length = MAXIMUM_TARGET_KEY_LENGTH)
    private String targetKey;

    @Column(nullable = false, length = MAXIMUM_DISPLAY_NAME_LENGTH)
    private String displayName;

    // 근거가 처음 나온 곳 (종류별 값, 화면 이름은 처리기가)
    @Column(length = 32)
    private String origin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReviewItemStatus status;

    // 처리한 동작 code (ReviewAction.code)
    @Column(length = 32)
    private String resolutionAction;

    @Column(length = 120)
    private String resolvedTarget;

    @Column(length = 50)
    private String resolvedBy;

    // 무시 기한 (지나서 근거가 오면 다시 대기), null 이면 영구
    private Instant ignoredUntil;

    @Column(nullable = false)
    private int evidenceCount;

    @Column(nullable = false)
    private Instant firstSeenAt;

    @Column(nullable = false)
    private Instant lastSeenAt;

    private Instant resolvedAt;

    public boolean isPending() {
        return status == ReviewItemStatus.PENDING;
    }

    /** 처리: 동작 code·결과 대상·처리한 사람 */
    public void resolve(String actionCode, String target, String actor, Instant resolvedAt) {
        mark(ReviewItemStatus.RESOLVED, actionCode, target, actor, resolvedAt);
        this.ignoredUntil = null;
    }

    /** 무시: 기한(null 이면 영구)까지 근거가 와도 대기로 올리지 않음 */
    public void ignore(String actionCode, String actor, Instant resolvedAt, Instant ignoredUntil) {
        mark(ReviewItemStatus.IGNORED, actionCode, null, actor, resolvedAt);
        this.ignoredUntil = ignoredUntil;
    }

    private void mark(ReviewItemStatus resolvedStatus, String actionCode, String target, String actor, Instant resolvedAt) {
        this.status = resolvedStatus;
        this.resolutionAction = actionCode;
        this.resolvedTarget = target;
        this.resolvedBy = actor;
        this.resolvedAt = resolvedAt;
    }
}
