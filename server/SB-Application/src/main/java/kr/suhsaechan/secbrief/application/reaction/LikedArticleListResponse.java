package kr.suhsaechan.secbrief.application.reaction;

import java.util.List;

/**
 * 좋아요한 소식 1쪽: 최근에 누른 순, 다음 쪽이 없으면 nextCursor null
 */
public record LikedArticleListResponse(List<LikedArticleCardResponse> items, String nextCursor) {
}
