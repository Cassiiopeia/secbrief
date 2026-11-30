package kr.suhsaechan.secbrief.application.review.story;

import java.math.BigDecimal;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryMember;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;

/**
 * 같은 사건 후보의 나온 곳 (review_item.origin, 32자 이내): {묶인 이유}:{유사도} (예: SIMILAR_TITLE:0.780) <-> 화면 이름
 */
final class StoryPairReviewOrigin {

    private static final String ORIGIN_DELIMITER = ":";

    private StoryPairReviewOrigin() {
    }

    /** 짝 판정 > 나온 곳 */
    static String toOrigin(StoryMatch match) {
        return match.reason().name() + ORIGIN_DELIMITER + ArticleStoryMember.toStoredScore(match.score()).toPlainString();
    }

    /** 나온 곳 > 화면 이름 (예: 제목 비슷 · 유사도 0.780), 모양이 다르면 빈 값 */
    static Optional<String> toLabel(String origin) {
        String[] reasonAndScore = origin == null ? new String[0] : origin.split(ORIGIN_DELIMITER);
        if (reasonAndScore.length != 2) {
            return Optional.empty();
        }
        try {
            StoryMatchReason matchReason = StoryMatchReason.valueOf(reasonAndScore[0]);
            BigDecimal score = new BigDecimal(reasonAndScore[1]);
            return Optional.of(AdminDisplayLabels.ofStoryMatchReason(matchReason) + " · 유사도 " + score.toPlainString());
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
    }
}
