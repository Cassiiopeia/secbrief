package kr.suhsaechan.secbrief.application.reaction;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 좋아요 결과: 기사 번호, 지금 주인이 누른 상태, 기사 좋아요 수
 */
public record ArticleLikeResponse(long articleId, @JsonProperty("isLiked") boolean isLiked, long likeCount) {
}
