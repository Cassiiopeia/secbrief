package kr.suhsaechan.secbrief.web.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 카카오 로그인 교환 요청: 카카오 ID 토큰, 앱이 로그인에 쓴 nonce
 */
public record KakaoFirebaseTokenRequest(
        @NotBlank(message = "카카오 로그인 정보가 없어요.") @Size(max = 4096, message = "카카오 로그인 정보가 너무 길어요.") String idToken,
        @NotBlank(message = "카카오 로그인 정보가 없어요.") @Size(max = 128, message = "카카오 로그인 정보가 너무 길어요.") String rawNonce
) {
}
