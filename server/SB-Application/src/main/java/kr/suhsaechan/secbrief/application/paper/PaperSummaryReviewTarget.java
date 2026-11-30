package kr.suhsaechan.secbrief.application.paper;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import kr.suhsaechan.secbrief.common.text.TextTruncation;

/**
 * 논문 요약 검토 대상 규칙 (review_kind PAPER_SUMMARY): 대상 키 paper:{논문 id}, 근거 = 실패 사유별 횟수
 */
public final class PaperSummaryReviewTarget {

    public static final String KIND_CODE = "PAPER_SUMMARY";
    // 나온 곳: 초록에 없는 수치가 남음 / 그 밖의 실패
    public static final String ORIGIN_UNSUPPORTED_NUMBER = "UNSUPPORTED_NUMBER";
    public static final String ORIGIN_SUMMARY_FAILED = "SUMMARY_FAILED";
    private static final String TARGET_KEY_PREFIX = "paper:";
    private static final Pattern TARGET_KEY = Pattern.compile("^paper:(\\d+)$");

    private PaperSummaryReviewTarget() {
    }

    public static ReviewSignal toSignal(long paperId, String displayTitle, String failureReason, boolean hasUnsupportedNumber) {
        String reason = failureReason == null ? "unknown" : failureReason;
        return new ReviewSignal(KIND_CODE, TARGET_KEY_PREFIX + paperId,
                TextTruncation.truncateKeepingSurrogatePairs(displayTitle, ReviewItem.MAXIMUM_DISPLAY_NAME_LENGTH),
                hasUnsupportedNumber ? ORIGIN_UNSUPPORTED_NUMBER : ORIGIN_SUMMARY_FAILED,
                ReviewEvidence.ofCount(TextTruncation.truncateKeepingSurrogatePairs("reason:" + reason,
                                ReviewEvidence.MAXIMUM_EVIDENCE_KEY_LENGTH),
                        TextTruncation.truncateKeepingSurrogatePairs(reason, ReviewEvidence.MAXIMUM_SAMPLE_TEXT_LENGTH), 1));
    }

    public static Optional<Long> findPaperId(String targetKey) {
        Matcher matcher = TARGET_KEY.matcher(targetKey == null ? "" : targetKey);
        return matcher.matches() ? Optional.of(Long.valueOf(matcher.group(1))) : Optional.empty();
    }

    /** 나온 곳 > 화면 이름 */
    public static String toOriginLabel(String origin) {
        if (ORIGIN_UNSUPPORTED_NUMBER.equals(origin)) {
            return "초록에 없는 수치";
        }
        return ORIGIN_SUMMARY_FAILED.equals(origin) ? "요약 3회 실패" : null;
    }
}
