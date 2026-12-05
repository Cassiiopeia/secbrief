package kr.suhsaechan.secbrief.member.account;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 로그인 공급자 2개 (이름이 그대로 API 값·DB 값): Firebase 토큰 firebase.sign_in_provider 값 > 공급자
 * 카카오 등은 다음 단계 (그 밖의 공급자 토큰은 거부)
 */
@Getter
@RequiredArgsConstructor
public enum AccountProvider {
    APPLE("apple.com", "Apple"),
    GOOGLE("google.com", "Google");

    // Firebase ID 토큰 firebase.sign_in_provider 값
    private final String firebaseSignInProvider;
    // 관리자 화면 표시 이름
    private final String label;

    public static Optional<AccountProvider> fromFirebaseSignInProvider(String signInProvider) {
        return Arrays.stream(values())
                .filter(provider -> provider.firebaseSignInProvider.equals(signInProvider))
                .findFirst();
    }
}
