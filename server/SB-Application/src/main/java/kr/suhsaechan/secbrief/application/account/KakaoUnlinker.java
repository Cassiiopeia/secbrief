package kr.suhsaechan.secbrief.application.account;

/**
 * 카카오 연결 끊기 (이미 끊겼으면 성공)
 */
public interface KakaoUnlinker {

    boolean isKakaoUnlinkConfigured();

    /** 실패하면 예외 */
    void unlink(String kakaoMemberId);
}
