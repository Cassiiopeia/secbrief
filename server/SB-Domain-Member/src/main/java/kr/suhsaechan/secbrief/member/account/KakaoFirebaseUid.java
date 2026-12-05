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

    /** uid > 카카오 회원번호 (카카오 uid 가 아니면 예외) */
    public static String toMemberId(String firebaseUid) {
        if (!isKakaoUid(firebaseUid)) {
            throw new IllegalArgumentException("not a kakao uid");
        }
        return firebaseUid.substring(PREFIX.length());
    }

    public static boolean isKakaoUid(String firebaseUid) {
        return firebaseUid != null && firebaseUid.startsWith(PREFIX) && firebaseUid.length() > PREFIX.length();
    }
}
