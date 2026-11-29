package kr.suhsaechan.secbrief.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;
import kr.suhsaechan.secbrief.member.entity.PushDeviceInterest;

/**
 * 관심 기술 1개 켜고 끄기 요청: 푸시 토큰 + 플랫폼 + 종류·code + 켬 여부 (다른 관심 기술은 그대로, #128)
 */
public record InterestToggleRequest(
        @NotBlank(message = "푸시 토큰을 보내 주세요.")
        @Size(max = PushDeviceRegisterRequest.MAXIMUM_PUSH_TOKEN_LENGTH, message = "푸시 토큰이 너무 길어요.")
        @Pattern(regexp = PushDeviceRegisterRequest.EXPO_PUSH_TOKEN_PATTERN, message = "푸시 토큰 형식을 확인해 주세요.")
        String pushToken,

        @NotNull(message = "플랫폼을 보내 주세요.")
        PushPlatform platform,

        @NotNull(message = "관심 기술 종류를 보내 주세요.")
        InterestKind kind,

        @NotBlank(message = "관심 기술 값을 보내 주세요.")
        @Pattern(regexp = InterestsRequest.CODE_PATTERN, message = "관심 기술 값을 확인해 주세요.")
        String code,

        // true 켬, false 끔
        @NotNull(message = "알림을 켤지 끌지 보내 주세요.")
        Boolean isSubscribed
) {

    public PushDeviceInterest toPushDeviceInterest() {
        return new PushDeviceInterest(kind, code);
    }
}
