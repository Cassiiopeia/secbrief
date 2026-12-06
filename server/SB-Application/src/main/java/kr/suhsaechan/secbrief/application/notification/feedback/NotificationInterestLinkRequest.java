package kr.suhsaechan.secbrief.application.notification.feedback;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;

/**
 * 알림 1건의 관심 기술 연결 조회 (#308): 이 기기의 푸시 토큰 (주소·로그에 남지 않게 본문으로 받음)
 */
public record NotificationInterestLinkRequest(
        @NotBlank(message = "푸시 토큰을 보내 주세요.")
        @Size(max = PushDeviceRegisterRequest.MAXIMUM_PUSH_TOKEN_LENGTH, message = "푸시 토큰이 너무 길어요.")
        @Pattern(regexp = PushDeviceRegisterRequest.EXPO_PUSH_TOKEN_PATTERN, message = "푸시 토큰 형식을 확인해 주세요.")
        String pushToken
) {
}
