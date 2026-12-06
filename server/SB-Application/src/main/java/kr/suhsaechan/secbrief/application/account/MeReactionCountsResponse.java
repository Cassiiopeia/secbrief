package kr.suhsaechan.secbrief.application.account;

/**
 * 프로필 숫자: 저장, 좋아요, 관심 사안, 그중 새 소식이 있는 사안, CVE 대응 기록 (#243)
 */
public record MeReactionCountsResponse(long saved, long liked, long followed, long followedWithNews, long cveResponses) {
}
