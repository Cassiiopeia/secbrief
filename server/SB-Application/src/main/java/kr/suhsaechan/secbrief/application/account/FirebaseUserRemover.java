package kr.suhsaechan.secbrief.application.account;

/**
 * Firebase 사용자 삭제 (이미 없으면 성공)
 */
public interface FirebaseUserRemover {

    boolean isConfigured();

    /** 실패하면 예외 */
    void deleteUser(String firebaseUid);
}
