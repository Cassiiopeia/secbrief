package kr.suhsaechan.secbrief.application.account;

/**
 * 로그아웃: 이 기기 푸시 토큰 (없으면 null, 기기 연결만 끊음)
 */
public record SignOutRequest(String pushToken) {
}
