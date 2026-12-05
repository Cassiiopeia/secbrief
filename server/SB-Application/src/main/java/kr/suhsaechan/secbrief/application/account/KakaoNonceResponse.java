package kr.suhsaechan.secbrief.application.account;

/** 카카오 로그인에 넣을 1회용 nonce, 남은 유효 시간(초) */
public record KakaoNonceResponse(String nonce, long expiresInSeconds) {
}
