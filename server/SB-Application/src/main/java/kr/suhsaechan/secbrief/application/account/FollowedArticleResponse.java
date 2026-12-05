package kr.suhsaechan.secbrief.application.account;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 관심 있어요 누르기·풀기 응답: 누른 기사, 지금 상태, 그 기사가 속한 사안(없으면 null)
 */
public record FollowedArticleResponse(long articleId, @JsonProperty("isFollowing") boolean isFollowing, Long storyId) {
}
