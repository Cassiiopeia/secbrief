package kr.suhsaechan.secbrief.web.auth;

/**
 * 카카오 로그인 교환 응답: Firebase signInWithCustomToken 에 넣을 커스텀 토큰
 */
public record KakaoFirebaseTokenResponse(String customToken) {
}
