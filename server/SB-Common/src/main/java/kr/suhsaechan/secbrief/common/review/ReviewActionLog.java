package kr.suhsaechan.secbrief.common.review;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.text.TextTruncation;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 검토 처리 기록 1건 (모든 종류 공통): 대상, 동작 code, 누가, 결과 대상, 설명 (무시 기한이 지나 다시 올린 것도 기록)
 */
@Entity
@Table(name = "review_action_log")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReviewActionLog {

    // 자동 동작(다시 올림)의 처리한 사람
    public static final String SYSTEM_ACTOR = "system";
    // 무시 기한이 지나 다시 대기로 올린 동작 code
    public static final String REOPEN_ACTION = "reopen";
    // review_action_log 열 길이
    private static final int MAXIMUM_ACTOR_LENGTH = 50;
    private static final int MAXIMUM_TARGET_LENGTH = 120;
    private static final int MAXIMUM_DETAIL_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long itemId;

    @Column(nullable = false, length = 40)
    private String kindCode;

    @Column(nullable = false, length = 32)
    private String action;

    @Column(nullable = false, length = MAXIMUM_ACTOR_LENGTH)
    private String actor;

    @Column(length = MAXIMUM_TARGET_LENGTH)
    private String resolvedTarget;

    @Column(length = MAXIMUM_DETAIL_LENGTH)
    private String detail;

    @Column(nullable = false)
    private Instant createdAt;

    /** 기록 1건 (길이 넘는 값은 자름) */
    public static ReviewActionLog create(long itemId, String kindCode, String action, String actor, String resolvedTarget,
                                         String detail, Instant createdAt) {
        ReviewActionLog actionLog = new ReviewActionLog();
        actionLog.itemId = itemId;
        actionLog.kindCode = kindCode;
        actionLog.action = action;
        actionLog.actor = truncate(actor == null || actor.isBlank() ? SYSTEM_ACTOR : actor, MAXIMUM_ACTOR_LENGTH);
        actionLog.resolvedTarget = truncate(resolvedTarget, MAXIMUM_TARGET_LENGTH);
        actionLog.detail = truncate(detail, MAXIMUM_DETAIL_LENGTH);
        actionLog.createdAt = createdAt;
        return actionLog;
    }

    private static String truncate(String text, int maximumLength) {
        return text == null ? null : TextTruncation.truncateKeepingSurrogatePairs(text, maximumLength);
    }
}
