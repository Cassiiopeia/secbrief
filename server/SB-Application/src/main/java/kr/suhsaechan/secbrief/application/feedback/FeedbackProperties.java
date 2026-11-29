package kr.suhsaechan.secbrief.application.feedback;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 제보 설정 (secbrief.feedback.*, 기본값은 application.yml): 보관 일수, 속도 제한 3개, 사진 긴 변
 */
@ConfigurationProperties(prefix = "secbrief.feedback")
public record FeedbackProperties(int retentionDays, int perDeviceHourlyLimit, int perDeviceDailyLimit,
                                 int globalHourlyLimit, int imageLongSidePixels) {
}
