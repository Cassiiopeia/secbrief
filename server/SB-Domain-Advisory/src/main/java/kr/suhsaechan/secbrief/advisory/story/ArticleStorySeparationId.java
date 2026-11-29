package kr.suhsaechan.secbrief.advisory.story;

import java.io.Serializable;

/**
 * 다시 묶지 않을 쌍의 키: 작은 기사 id, 큰 기사 id
 */
public record ArticleStorySeparationId(Long articleIdLow, Long articleIdHigh) implements Serializable {

    /** 두 기사 > 키 (순서 무관) */
    public static ArticleStorySeparationId of(long firstArticleId, long secondArticleId) {
        return new ArticleStorySeparationId(Math.min(firstArticleId, secondArticleId), Math.max(firstArticleId, secondArticleId));
    }
}
