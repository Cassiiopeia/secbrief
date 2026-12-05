package kr.suhsaechan.secbrief.member.account;

/**
 * 계정의 관심 수, 그중 새 소식이 있는 수
 */
public record FollowedArticleCounts(int followedCount, int withNewsCount) {
}
