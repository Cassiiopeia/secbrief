package kr.suhsaechan.secbrief.application.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * 로그인 요청: 플랫폼, 푸시 토큰(있으면 기기 연결), 기기 값(선택, 보내면 바로 옮기기)
 */
public record AccountSignInRequest(
        String platform,
        @Size(max = 255, message = "푸시 토큰이 너무 길어요.") String pushToken,
        @Valid DeviceStateRequest deviceState
) {
}
