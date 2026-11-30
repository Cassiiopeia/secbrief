package kr.suhsaechan.secbrief.application.notification.feedback;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import kr.suhsaechan.secbrief.member.dto.PushDeviceRegisterRequest;

/**
 * 알림 피드백 요청 (#165): 종류 + 사유 code(관련 없어요만) + 푸시 토큰(선택, 기기 단위로 1번만 셈) + 기사 번호(선택, 그 기사만)
 * 토큰이 없으면 건수만 남기고 관심 기술 연결은 알려 주지 않음
 */
public record NotificationFeedbackRequest(
        @NotNull(message = "피드백 종류를 보내 주세요.")
        NotificationFeedbackKind kind,

        @Size(max = MAXIMUM_REASON_CODE_LENGTH, message = "사유 값을 확인해 주세요.")
        String reasonCode,

        @Size(max = PushDeviceRegisterRequest.MAXIMUM_PUSH_TOKEN_LENGTH, message = "푸시 토큰이 너무 길어요.")
        @Pattern(regexp = PushDeviceRegisterRequest.EXPO_PUSH_TOKEN_PATTERN, message = "푸시 토큰 형식을 확인해 주세요.")
        String pushToken,

        Long articleId
) {

    // notification_feedback_reason.code 열 길이
    public static final int MAXIMUM_REASON_CODE_LENGTH = 40;
}
