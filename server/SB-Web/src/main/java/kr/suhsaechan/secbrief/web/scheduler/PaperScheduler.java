package kr.suhsaechan.secbrief.web.scheduler;

import kr.suhsaechan.secbrief.application.paper.PaperAbstractBackfillService;
import kr.suhsaechan.secbrief.application.paper.PaperCollectService;
import kr.suhsaechan.secbrief.application.paper.PaperDigestService;
import kr.suhsaechan.secbrief.application.paper.PaperSummaryProcessService;
import kr.suhsaechan.secbrief.application.paper.PaperTrendService;
import kr.suhsaechan.secbrief.web.config.SchedulingConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 보안 논문 틱 5개 (#193): 출처 수집(10분), 초록 요약(5분), 초록 없음 논문 초록 다시 받기(10분, #221), 지난주 트렌드 다시 계산(1시간), 논문 묶음 알림(15분)
 * secbrief.paper.enabled=false 면 빈을 만들지 않음 (테스트), 묶음 알림은 secbrief.push.enabled 도 켜져 있어야 보냄
 * 논문 전용 실행기(paperTaskScheduler, #225)에서 돌아 기사 작업과 서로 막지 않음
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "secbrief.paper.enabled", havingValue = "true", matchIfMissing = true)
public class PaperScheduler {

    private final PaperCollectService paperCollectService;
    private final PaperSummaryProcessService paperSummaryProcessService;
    private final PaperAbstractBackfillService paperAbstractBackfillService;
    private final PaperTrendService paperTrendService;
    private final PaperDigestService paperDigestService;
    @Value("${secbrief.push.enabled}")
    private boolean isPushEnabled;

    @Scheduled(scheduler = SchedulingConfig.PAPER_TASK_SCHEDULER,
            fixedDelayString = "${secbrief.paper.collect-tick-milliseconds}",
            initialDelayString = "${secbrief.paper.collect-initial-delay-milliseconds}")
    public void collectPapers() {
        paperCollectService.collectDueSources();
    }

    @Scheduled(scheduler = SchedulingConfig.PAPER_TASK_SCHEDULER,
            fixedDelayString = "${secbrief.paper.summary-tick-milliseconds}",
            initialDelayString = "${secbrief.paper.summary-initial-delay-milliseconds}")
    public void summarizePapers() {
        paperSummaryProcessService.processPendingSummaries();
    }

    @Scheduled(scheduler = SchedulingConfig.PAPER_TASK_SCHEDULER,
            fixedDelayString = "${secbrief.paper.abstract-backfill-tick-milliseconds}",
            initialDelayString = "${secbrief.paper.abstract-backfill-initial-delay-milliseconds}")
    public void backfillPaperAbstracts() {
        try {
            paperAbstractBackfillService.backfillMissingAbstracts();
        } catch (RuntimeException exception) {
            log.warn("[paper abstract] tick failed : cause={}", exception.getClass().getSimpleName());
        }
    }

    @Scheduled(scheduler = SchedulingConfig.PAPER_TASK_SCHEDULER,
            fixedDelayString = "${secbrief.paper.trend-tick-milliseconds}",
            initialDelayString = "${secbrief.paper.trend-initial-delay-milliseconds}")
    public void generateLastWeekTrend() {
        try {
            paperTrendService.refreshLastWeek();
        } catch (RuntimeException exception) {
            log.warn("[paper trend] tick failed : cause={}", exception.getClass().getSimpleName());
        }
    }

    @Scheduled(scheduler = SchedulingConfig.PAPER_TASK_SCHEDULER,
            fixedDelayString = "${secbrief.paper.digest-tick-milliseconds}",
            initialDelayString = "${secbrief.paper.digest-initial-delay-milliseconds}")
    public void sendPaperDigests() {
        if (isPushEnabled) {
            paperDigestService.sendDueDigests();
        }
    }
}
