package kr.suhsaechan.secbrief.application.reaction;

/**
 * 좋아요 누르기·풀기 요청: 설치 id (로그인했으면 계정이 주인이라 쓰지 않음)
 */
public record ArticleLikeRequest(String installationId) {
}
