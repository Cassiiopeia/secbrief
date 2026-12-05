package kr.suhsaechan.secbrief.application.reaction;

import java.util.List;

/**
 * 요청한 기사 중 주인이 누른 기사 번호 (요청 순서)
 */
public record ArticleLikeStateResponse(List<Long> likedArticleIds) {
}
