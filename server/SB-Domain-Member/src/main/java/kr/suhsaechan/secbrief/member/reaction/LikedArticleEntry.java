package kr.suhsaechan.secbrief.member.reaction;

import java.time.Instant;

public record LikedArticleEntry(long articleId, Instant likedAt) {
}
