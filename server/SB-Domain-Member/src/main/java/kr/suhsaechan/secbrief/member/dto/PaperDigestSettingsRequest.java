package kr.suhsaechan.secbrief.member.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Set;
import kr.suhsaechan.secbrief.member.constant.PaperDigestCadence;
import kr.suhsaechan.secbrief.member.constant.PushPlatform;

/**
 * 논문 묶음 알림 설정 요청 (#193): 푸시 토큰 + 플랫폼 + 주기(OFF·WEEKLY) + 구독 분야(비우면 모든 분야) + 요일·시각(HH:mm) + 기기 시간대(선택)
 * 다른 알림 설정(켠 종류·관심 기술·방해 금지)은 그대로
 */
public record PaperDigestSettingsRequest(
        @NotBlank(message = "푸시 토큰을 보내 주세요.")
        @Size(max = PushDeviceRegisterRequest.MAXIMUM_PUSH_TOKEN_LENGTH, message = "푸시 토큰이 너무 길어요.")
        @Pattern(regexp = PushDeviceRegisterRequest.EXPO_PUSH_TOKEN_PATTERN, message = "푸시 토큰 형식을 확인해 주세요.")
        String pushToken,

        @NotNull(message = "플랫폼을 보내 주세요.")
        PushPlatform platform,

        @NotNull(message = "받을 주기를 보내 주세요.")
        PaperDigestCadence cadence,

        // paper_topic.code (모르는·숨긴 code 는 빠짐)
        @Size(max = MAXIMUM_TOPIC_COUNT, message = "분야를 너무 많이 골랐어요.")
        Set<@Pattern(regexp = TOPIC_CODE_PATTERN, message = "분야 값을 확인해 주세요.") String> topicCodes,

        // MONDAY ~ SUNDAY (없으면 월요일)
        DayOfWeek dayOfWeek,

        // 없으면 09:00
        @JsonFormat(pattern = QuietHoursRequest.TIME_PATTERN) LocalTime deliveryTime,

        // IANA 시간대 (없으면 저장된 방해 금지 시간대, 새 기기는 Asia/Seoul)
        @Size(max = 64, message = "시간대 값이 너무 길어요.")
        String timeZone
) {

    // paper_topic.code 모양 (PaperTopic 코드 규칙과 같음)
    public static final String TOPIC_CODE_PATTERN = "^[A-Z][A-Z0-9_]{0,31}$";
    public static final int MAXIMUM_TOPIC_COUNT = 50;
}
