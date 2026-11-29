package kr.suhsaechan.secbrief.application.feedback;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.member.feedback.FeedbackReportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 제보 보관 정리: 보관 일수(기본 180일) 지난 제보를 500건씩 > 사진 객체 지우기 > 제보·사진 행 지우기
 * 사진 객체 지우기가 실패해도 행은 지움 (비공개 버킷이라 남은 객체는 화면에 다시 나오지 않음, 로그로 남김)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeedbackRetentionService {

    // 한 번에 지울 제보 수
    private static final int DELETE_BATCH_SIZE = 500;

    private final FeedbackReportRepository feedbackReportRepository;
    private final FeedbackImageProcessor feedbackImageProcessor;
    private final FeedbackProperties feedbackProperties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /**
     * @return 지운 제보 수
     */
    public int deleteExpiredReports() {
        Instant createdBefore = clock.instant().minus(Duration.ofDays(feedbackProperties.retentionDays()));
        int deletedReportCount = 0;
        while (true) {
            List<Long> expiredReportIds = feedbackReportRepository.findIdsCreatedBefore(createdBefore, Limit.of(DELETE_BATCH_SIZE));
            if (expiredReportIds.isEmpty()) {
                break;
            }
            int deletedImageCount = feedbackImageProcessor.deleteAll(feedbackReportRepository.findImageObjectKeys(expiredReportIds));
            Integer deletedInBatch = transactionTemplate.execute(status -> feedbackReportRepository.deleteAllByIdIn(expiredReportIds));
            deletedReportCount += deletedInBatch == null ? 0 : deletedInBatch;
            log.info("[feedback retention] deleted : reports={}, images={}", deletedInBatch, deletedImageCount);
            if (expiredReportIds.size() < DELETE_BATCH_SIZE) {
                break;
            }
        }
        return deletedReportCount;
    }
}
