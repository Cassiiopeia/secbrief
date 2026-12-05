package kr.suhsaechan.secbrief.member.account;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 계정 삭제 뒤 공급자 정리 작업 (이름이 DB 값)
 */
@Getter
@RequiredArgsConstructor
public enum ProviderCleanupTask {
    FIREBASE_USER_DELETE("Firebase 사용자 삭제"),
    KAKAO_UNLINK("카카오 연결 끊기");

    private final String label;
}
