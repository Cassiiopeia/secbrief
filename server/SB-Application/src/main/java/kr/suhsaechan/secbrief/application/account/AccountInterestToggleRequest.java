package kr.suhsaechan.secbrief.application.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import kr.suhsaechan.secbrief.member.constant.InterestKind;
import kr.suhsaechan.secbrief.member.dto.InterestsRequest;

/**
 * 계정 관심 기술 1개 켜고 끄기: 기존 InterestToggleRequest 모양 (pushToken·platform 은 선택, 있으면 응답에 그 기기 알림 종류·방해 금지 시간)
 */
public record AccountInterestToggleRequest(
        String pushToken,
        String platform,
        @NotNull(message = "관심 기술 종류를 보내 주세요.")
        InterestKind kind,
        @NotBlank(message = "관심 기술 값을 보내 주세요.")
        @Pattern(regexp = InterestsRequest.CODE_PATTERN, message = "관심 기술 값을 확인해 주세요.")
        String code,
        // true 켬, false 끔
        @NotNull(message = "알림을 켤지 끌지 보내 주세요.")
        Boolean isSubscribed
) {
}
