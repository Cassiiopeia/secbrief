package kr.suhsaechan.secbrief.application.feedback;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 제보 속도 제한 3개 (DB 기준이라 두 컨테이너·재시작에도 같음): 기기당 1시간, 기기당 하루, 전체 1시간
 * 넘으면 FEEDBACK_RATE_LIMITED (429)
 */
@Component
@RequiredArgsConstructor
public class FeedbackRateLimiter {

    private static final Duration ONE_HOUR = Duration.ofHours(1);
    private static final Duration ONE_DAY = Duration.ofDays(1);

    private final FeedbackReportRepository feedbackReportRepository;
    private final FeedbackProperties feedbackProperties;
    private final Clock clock;

    public void requireAllowed(String installationIdHash) {
        Instant now = clock.instant();
        boolean isOverDeviceHourly = feedbackReportRepository.countByInstallationIdHashAndCreatedAtAfter(
                installationIdHash, now.minus(ONE_HOUR)) >= feedbackProperties.perDeviceHourlyLimit();
        boolean isOverDeviceDaily = !isOverDeviceHourly && feedbackReportRepository.countByInstallationIdHashAndCreatedAtAfter(
                installationIdHash, now.minus(ONE_DAY)) >= feedbackProperties.perDeviceDailyLimit();
        boolean isOverGlobalHourly = !isOverDeviceHourly && !isOverDeviceDaily
                && feedbackReportRepository.countByCreatedAtAfter(now.minus(ONE_HOUR)) >= feedbackProperties.globalHourlyLimit();
        if (isOverDeviceHourly || isOverDeviceDaily || isOverGlobalHourly) {
            String limitName = isOverDeviceHourly ? "device hourly" : isOverDeviceDaily ? "device daily" : "global hourly";
            throw new CustomException(ErrorCode.FEEDBACK_RATE_LIMITED, limitName);
        }
    }
}
