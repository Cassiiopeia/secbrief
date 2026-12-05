package kr.suhsaechan.secbrief.member.account;

/**
 * 카카오 계정의 Firebase uid 모양: kakao:<회원번호> (회원번호는 따로 저장하지 않음)
 */
public final class KakaoFirebaseUid {

    private static final String PREFIX = "kakao:";

    private KakaoFirebaseUid() {
    }

    public static String of(String kakaoMemberId) {
        return PREFIX + kakaoMemberId;
    }

    public static boolean isKakaoUid(String firebaseUid) {
        return firebaseUid != null && firebaseUid.startsWith(PREFIX) && firebaseUid.length() > PREFIX.length();
    }
}
