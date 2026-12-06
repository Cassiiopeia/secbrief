package kr.suhsaechan.secbrief.web.auth;

/**
 * 검증한 카카오 ID 토큰의 회원: 회원번호, 프로필 사진 주소 (사진 동의가 없으면 null)
 */
public record KakaoMember(String memberId, String profileImageUrl) {
}
