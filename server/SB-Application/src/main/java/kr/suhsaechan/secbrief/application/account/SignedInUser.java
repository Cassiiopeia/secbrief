package kr.suhsaechan.secbrief.application.account;

import kr.suhsaechan.secbrief.member.account.AccountProvider;

/**
 * 검증한 Firebase ID 토큰의 사용자: uid(토큰 sub), 로그인 공급자, 프로필 사진 주소(없으면 null) (이름·이메일은 버림)
 */
public record SignedInUser(String firebaseUid, AccountProvider provider, String profileImageUrl) {
}
