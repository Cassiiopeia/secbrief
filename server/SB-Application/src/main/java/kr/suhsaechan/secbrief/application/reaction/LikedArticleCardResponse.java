package kr.suhsaechan.secbrief.application.reaction;

import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;

public record LikedArticleCardResponse(Instant likedAt, ArticleResponse article) {
}
