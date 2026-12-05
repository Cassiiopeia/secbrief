package kr.suhsaechan.secbrief.application.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * 로그인 요청: 설치 id(좋아요 옮기기), 플랫폼, 푸시 토큰(있으면 기기 연결), 기기 상태 (설계 §6.3)
 */
public record AccountSignInRequest(
        String installationId,
        String platform,
        @Size(max = 255, message = "푸시 토큰이 너무 길어요.") String pushToken,
        @Valid DeviceStateRequest deviceState
) {
}
