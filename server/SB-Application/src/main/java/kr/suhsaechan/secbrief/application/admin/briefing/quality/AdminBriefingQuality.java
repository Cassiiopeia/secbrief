package kr.suhsaechan.secbrief.application.admin.briefing.quality;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.common.review.ReviewItemStatus;

/**
 * 기사 1건의 마지막 품질 점검 (브리핑 미리보기): 점검 시각·범위 이름, 의심 근거 글(필드·값·원문 쪽 값), 검토 대상 id·상태 (의심 아니면 null)
 */
public record AdminBriefingQuality(Instant checkedAt, String scopeLabel, List<String> suspicionTexts, Long reviewItemId,
                                   ReviewItemStatus reviewItemStatus) {

    public boolean isSuspicious() {
        return !suspicionTexts.isEmpty();
    }

    public boolean isReviewPending() {
        return reviewItemStatus == ReviewItemStatus.PENDING;
    }
}
