package kr.suhsaechan.secbrief.member.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import kr.suhsaechan.secbrief.member.constant.PaperDigestCadence;
import kr.suhsaechan.secbrief.member.entity.PaperDigestSettings;
import kr.suhsaechan.secbrief.member.entity.PushDevice;

/**
 * 저장된 논문 묶음 알림 설정 (#193): 주기, 구독 분야(빈 목록 = 모든 분야, 글자순), 요일, 시각, 기기 시간대, 기기 행이 남았는지
 */
public record PaperDigestSettingsResponse(
        PaperDigestCadence cadence,
        List<String> topicCodes,
        DayOfWeek dayOfWeek,
        @JsonFormat(pattern = QuietHoursRequest.TIME_PATTERN) LocalTime deliveryTime,
        String timeZone,
        // 끄면서 받을 알림이 하나도 없어 기기 행을 지웠으면 false
        @JsonProperty("isDeviceRegistered") boolean isDeviceRegistered
) {

    public static PaperDigestSettingsResponse from(PushDevice pushDevice) {
        PaperDigestSettings settings = pushDevice.getPaperDigestSettings();
        return new PaperDigestSettingsResponse(settings.getCadence(), pushDevice.getPaperTopicCodes().stream().sorted().toList(),
                settings.getDayOfWeek(), settings.getDeliveryTime(), pushDevice.getQuietHours().getTimeZone(), true);
    }

    /** 기기를 지웠을 때 (요청 값 그대로, 주기는 꺼짐) */
    public static PaperDigestSettingsResponse unregistered(List<String> topicCodes, DayOfWeek dayOfWeek,
                                                           LocalTime deliveryTime, String timeZone) {
        return new PaperDigestSettingsResponse(PaperDigestCadence.OFF, topicCodes, dayOfWeek, deliveryTime, timeZone, false);
    }
}
