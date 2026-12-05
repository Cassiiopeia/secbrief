package kr.suhsaechan.secbrief.advisory.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 기사 상세를 보는 계정의 반응 상태 (회원 도메인 값이라 웹 계층이 채움)
 */
public record ArticleViewerResponse(@JsonProperty("isSaved") boolean isSaved, @JsonProperty("isLiked") boolean isLiked,
                                    @JsonProperty("isFollowing") boolean isFollowing) {
}
