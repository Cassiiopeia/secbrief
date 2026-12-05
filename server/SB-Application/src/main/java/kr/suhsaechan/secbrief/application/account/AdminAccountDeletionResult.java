package kr.suhsaechan.secbrief.application.account;

/**
 * 관리자 계정 삭제 결과: Firebase uid, Firebase 사용자까지 지웠는지 (아니면 다시 시도 목록에 남음)
 */
public record AdminAccountDeletionResult(String firebaseUid, boolean isFirebaseUserDeleted) {
}
