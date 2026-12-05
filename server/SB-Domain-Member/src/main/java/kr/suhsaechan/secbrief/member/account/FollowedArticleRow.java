package kr.suhsaechan.secbrief.member.account;

import java.time.Instant;

/**
 * 관심 사안 1건의 지금 값: 누른 기사, 묶음(없으면 null), 사안 기사 수, 마지막으로 본 뒤 들어온 수, 가장 최근 게시일
 */
public record FollowedArticleRow(long articleId, Long storyId, int articleCount, int newArticleCount, Instant lastPublishedAt) {
}
