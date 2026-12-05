package kr.suhsaechan.secbrief.member.account;

/**
 * 후속 알림 후보 1건: 계정, 누른 기사, 묶음(없으면 null), 새 기사 수, 가장 최근에 들어온 기사
 */
public record FollowedStoryAlertCandidate(long accountId, long followedArticleId, Long storyId, int newArticleCount,
                                          long latestArticleId) {
}
