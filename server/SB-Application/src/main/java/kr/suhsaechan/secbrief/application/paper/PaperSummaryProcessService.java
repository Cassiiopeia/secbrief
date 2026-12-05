package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.PaperTopicQueryService;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummarizer;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummaryAttempt;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperSummaryRequest;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTitleClassifier;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTitleClassifier.PaperTitleClassification;
import kr.suhsaechan.secbrief.advisory.paper.summary.PaperTopicChoice;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 논문 요약 묶음 처리 (#193): 제공자 확인 > 하루 예산 > 하루 호출 상한 > 대기 논문 batch 건 (최신 게시 먼저) > 건별 시도 > 기록
 * > 남은 호출로 초록 없는 논문 제목 분류 1묶음 (한국어 제목·분야)
 * 시도 1회 = 작성 > 검증(수치는 초록에 있는 값만) > 고쳐 쓰기 1회, 제공자 호출 실패는 기록 없이 틱 중단, 초록은 로그에 남기지 않음
 */
@Slf4j
@Service
public class PaperSummaryProcessService {

    private final PaperSummarizer paperSummarizer;
    private final PaperRepository paperRepository;
    private final PaperTopicQueryService paperTopicQueryService;
    private final PaperSummaryResultRecorder paperSummaryResultRecorder;
    private final PaperTitleClassifier paperTitleClassifier;
    private final SystemConfigService systemConfigService;
    private final AiBudgetGuard aiBudgetGuard;
    private final Clock clock;
    // 한 틱이 새 건을 시작할 수 있는 시간 (주기 작업 스레드를 오래 붙잡지 않게)
    private final Duration tickBudget;
    // 호출 수를 센 서울 날짜와 그 날의 호출 수 (서버를 다시 띄우면 0부터)
    private LocalDate countedDate;
    private int countedCallCount;
    // 하루 호출 상한에 닿은 서울 날짜 (감시 스레드가 읽음, 없으면 null)
    private volatile LocalDate dailyLimitReachedDate;

    public PaperSummaryProcessService(PaperSummarizer paperSummarizer, PaperRepository paperRepository,
                                      PaperTopicQueryService paperTopicQueryService,
                                      PaperSummaryResultRecorder paperSummaryResultRecorder,
                                      PaperTitleClassifier paperTitleClassifier, SystemConfigService systemConfigService, AiBudgetGuard aiBudgetGuard,
                                      Clock clock, @Value("${secbrief.paper.summary-tick-budget-seconds}") long tickBudgetSeconds) {
        this.paperSummarizer = paperSummarizer;
        this.paperRepository = paperRepository;
        this.paperTopicQueryService = paperTopicQueryService;
        this.paperSummaryResultRecorder = paperSummaryResultRecorder;
        this.paperTitleClassifier = paperTitleClassifier;
        this.systemConfigService = systemConfigService;
        this.aiBudgetGuard = aiBudgetGuard;
        this.clock = clock;
        this.tickBudget = Duration.ofSeconds(tickBudgetSeconds);
    }

    /** @return 이번 틱에 요약을 저장한 논문 수 */
    public synchronized int processPendingSummaries() {
        if (!paperSummarizer.isAvailable() || aiBudgetGuard.isBudgetExhausted()) {
            return 0;
        }
        int dailyLimit = systemConfigService.getInt(ConfigKey.PAPER_SUMMARY_DAILY_LIMIT);
        int remainingDailyCallCount = toRemainingDailyCallCount(dailyLimit);
        recordDailyLimitState(dailyLimit);
        if (remainingDailyCallCount <= 0) {
            log.debug("[paper summary] skipped : daily limit reached, limit={}", dailyLimit);
            return 0;
        }
        int batchSize = systemConfigService.getInt(ConfigKey.PAPER_SUMMARY_BATCH_SIZE);
        List<Paper> pendingPapers = paperRepository.findSummaryTargets(PaperSummaryStatus.PENDING,
                Limit.of(Math.min(batchSize, remainingDailyCallCount)));
        List<PaperTopicChoice> topicChoices = paperTopicQueryService.findTopicChoices();
        Instant deadline = clock.instant().plus(tickBudget);
        int doneCount = 0;
        int failedCount = 0;
        boolean isProviderFailed = false;
        for (Paper paper : pendingPapers) {
            int remainingModelCallCount = dailyLimit - countedCallCount;
            if (clock.instant().isAfter(deadline) || remainingModelCallCount <= 0) {
                break;
            }
            PaperSummaryStep step = summarizeAndRecord(paper, topicChoices, remainingModelCallCount);
            if (step == PaperSummaryStep.PROVIDER_FAILED) {
                isProviderFailed = true;
                break;
            }
            doneCount += step == PaperSummaryStep.DONE ? 1 : 0;
            failedCount += step == PaperSummaryStep.FAILED ? 1 : 0;
        }
        if (!pendingPapers.isEmpty()) {
            log.info("[paper summary] processed : provider={}, done={}, failed={}, read={}",
                    paperSummarizer.getProviderCode(), doneCount, failedCount, pendingPapers.size());
        }
        // 남은 호출이 있으면 초록 없는 논문 제목 분류 1묶음 (제공자 장애 틱은 건너뜀)
        if (!isProviderFailed && dailyLimit - countedCallCount > 0 && clock.instant().isBefore(deadline)) {
            classifyTitles(topicChoices);
        }
        recordDailyLimitState(dailyLimit);
        return doneCount;
    }

    /** 그 서울 날짜에 하루 호출 상한에 닿았는지 (감시용) */
    public boolean isDailyLimitReached(LocalDate seoulDate) {
        return seoulDate.equals(dailyLimitReachedDate);
    }

    // 상한 0(요약 끔)은 닿음으로 보지 않음
    private void recordDailyLimitState(int dailyLimit) {
        dailyLimitReachedDate = dailyLimit > 0 && countedCallCount >= dailyLimit ? countedDate : null;
    }

    // 제목 분류 1묶음 (호출 1번): 응답에 없던 논문도 분류 시각을 남김
    private void classifyTitles(List<PaperTopicChoice> topicChoices) {
        List<Paper> targets = paperRepository.findTitleClassificationTargets(Limit.of(PaperTitleClassifier.TITLES_PER_REQUEST));
        if (targets.isEmpty()) {
            return;
        }
        Map<Integer, PaperTitleClassification> classificationByIndex;
        try {
            classificationByIndex = paperTitleClassifier.classify(targets.stream().map(Paper::getTitle).toList(), topicChoices);
        } catch (RuntimeException exception) {
            log.warn("[paper title] failed 502 : provider call failed, retry next tick : cause={}",
                    exception.getClass().getSimpleName());
            return;
        }
        countedCallCount++;
        Map<Long, PaperTitleClassification> classificationByPaperId = new HashMap<>();
        classificationByIndex.forEach((index, classification) ->
                classificationByPaperId.put(targets.get(index).getId(), classification));
        paperSummaryResultRecorder.recordTitleClassifications(targets.stream().map(Paper::getId).toList(),
                classificationByPaperId);
        log.info("[paper title] classified : read={}, classified={}", targets.size(), classificationByPaperId.size());
    }

    // 논문 1편: 시도 > 기록 (제공자 호출 실패는 기록 없이 중단)
    private PaperSummaryStep summarizeAndRecord(Paper paper, List<PaperTopicChoice> topicChoices, int remainingModelCallCount) {
        String abstractHash = paper.getAbstractHash();
        PaperSummaryAttempt attempt;
        try {
            attempt = PaperSummaryAttempt.attempt(paperSummarizer, new PaperSummaryRequest(paper.getTitle(),
                    paper.getVenueName(), List.of(), paper.getAbstractText(), topicChoices), remainingModelCallCount);
        } catch (RuntimeException exception) {
            log.warn("[paper summary] failed 502 : provider call failed, retry next tick : provider={}, cause={}",
                    paperSummarizer.getProviderCode(), exception.getClass().getSimpleName());
            return PaperSummaryStep.PROVIDER_FAILED;
        }
        countedCallCount += attempt.modelCallCount();
        try {
            if (attempt.isAccepted()) {
                boolean isRecorded = paperSummaryResultRecorder.recordSuccess(paper.getId(), abstractHash,
                        attempt.acceptedDraft());
                return isRecorded ? PaperSummaryStep.DONE : PaperSummaryStep.SKIPPED;
            }
            log.warn("[paper summary] failed : paperId={}, cause={}", paper.getId(), attempt.failureReason());
            paperSummaryResultRecorder.recordFailure(paper.getId(), abstractHash, attempt.failureReason(),
                    attempt.hasUnsupportedNumber());
            return PaperSummaryStep.FAILED;
        } catch (RuntimeException exception) {
            log.error("[paper summary] record failed : paperId={}, cause={}", paper.getId(),
                    exception.getClass().getSimpleName());
            return PaperSummaryStep.FAILED;
        }
    }

    // 오늘(서울 날짜) 남은 호출 수: 날짜가 바뀌면 0부터
    private int toRemainingDailyCallCount(int dailyLimit) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), SeoulCalendar.SEOUL);
        if (!today.equals(countedDate)) {
            countedDate = today;
            countedCallCount = 0;
        }
        return dailyLimit - countedCallCount;
    }

    private enum PaperSummaryStep {
        DONE,
        FAILED,
        SKIPPED,
        PROVIDER_FAILED
    }
}
