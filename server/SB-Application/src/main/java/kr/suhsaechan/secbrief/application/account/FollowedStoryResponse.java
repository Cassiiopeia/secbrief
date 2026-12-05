package kr.suhsaechan.secbrief.application.account;

import java.time.Instant;

/**
 * 관심 사안 1건: 누른 기사의 제목(한국어 제목 우선)·출처, 사안 기사 수와 새 소식 수
 */
public record FollowedStoryResponse(long followedArticleId, Long storyId, String title, int articleCount, int newArticleCount,
                                    Instant lastPublishedAt, String sourceName) {
}
