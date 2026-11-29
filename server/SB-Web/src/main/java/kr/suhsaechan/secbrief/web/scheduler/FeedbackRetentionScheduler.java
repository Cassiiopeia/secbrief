package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.feedback.FeedbackRetentionService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 제보 보관 정리 틱 (6시간): 보관 일수(180일) 지난 제보·사진 삭제 (#149)
 * secbrief.feedback.retention-enabled=false 면 빈을 만들지 않음 (테스트는 서비스를 직접 부름)
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.feedback.retention-enabled", havingValue = "true", matchIfMissing = true)
public class FeedbackRetentionScheduler {

    private final FeedbackRetentionService feedbackRetentionService;

    @Scheduled(fixedDelayString = "${secbrief.feedback.retention-tick-milliseconds}",
            initialDelayString = "${secbrief.feedback.retention-initial-delay-milliseconds}")
    public void deleteExpiredReports() {
        feedbackRetentionService.deleteExpiredReports();
    }
}
