package kr.suhsaechan.secbrief.advisory.story;

import java.util.Optional;

/**
 * 같은 사건 후보 쌍의 공통 검토 큐 대상 키 (#163, review_item.target_key): {작은 기사 id}:{큰 기사 id} (순서 무관하게 같은 키)
 */
public record StoryPairKey(long articleIdLow, long articleIdHigh) {

    // review_kind.code (V0.18.0)
    public static final String REVIEW_KIND_CODE = "STORY_PAIR";
    private static final String KEY_DELIMITER = ":";

    public static StoryPairKey of(long firstArticleId, long secondArticleId) {
        return new StoryPairKey(Math.min(firstArticleId, secondArticleId), Math.max(firstArticleId, secondArticleId));
    }

    /** 대상 키 글자 > 쌍 (모양이 다르면 빈 값) */
    public static Optional<StoryPairKey> parse(String targetKey) {
        String[] articleIds = targetKey == null ? new String[0] : targetKey.split(KEY_DELIMITER);
        if (articleIds.length != 2) {
            return Optional.empty();
        }
        try {
            return Optional.of(of(Long.parseLong(articleIds[0]), Long.parseLong(articleIds[1])));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }

    public String toTargetKey() {
        return articleIdLow + KEY_DELIMITER + articleIdHigh;
    }

    public ArticleStorySeparationId toSeparationId() {
        return new ArticleStorySeparationId(articleIdLow, articleIdHigh);
    }
}
