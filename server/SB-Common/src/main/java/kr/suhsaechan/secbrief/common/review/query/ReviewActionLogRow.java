package kr.suhsaechan.secbrief.common.review.query;

import java.time.Instant;

/**
 * 처리 기록 1행: 대상 id·표기, 종류 배지 이름, 동작 code·이름, 누가, 결과 대상, 설명, 때
 */
public record ReviewActionLogRow(long id, long itemId, String displayName, String kindCode, String kindShortName,
                                 String action, String actionLabel, String actor, String resolvedTarget, String detail,
                                 Instant createdAt) {

    /** 동작 이름을 붙인 새 행 (이름은 처리기 동작 목록에서) */
    public ReviewActionLogRow withActionLabel(String label) {
        return new ReviewActionLogRow(id, itemId, displayName, kindCode, kindShortName, action, label, actor, resolvedTarget,
                detail, createdAt);
    }
}
