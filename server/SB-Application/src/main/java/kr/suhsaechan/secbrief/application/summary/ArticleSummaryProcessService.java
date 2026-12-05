package kr.suhsaechan.secbrief.application.summary;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.policy.SourceTextPolicy;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummarizer;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryAttempt;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryDailyUsage;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryUsageBoard;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryHarness;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryRequest;
import kr.suhsaechan.secbrief.advisory.summary.SummaryWritingKind;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 요약 묶음 처리: 제공자 확인 > AI 예산(하루·이번 달) 확인 > 하루 호출 상한 확인 > 대기(PENDING) 기사 batchSize 건
 * (먼저 할 기사 > NOTABLE > 최신순) > 남은 자리에 원문이 바뀐 기사 다시 쓰기 (#153, 하루 상한 따로) > 건별 요약 시도 > 기록 > 오늘 사용량 게시
 * 하루 상한 중 SUMMARY_HIGH_PRIORITY_RESERVE_PERCENT 는 먼저 할 기사(긴급·KEV·CVSS 9.0 이상·HEADLINE) 몫: 다른 기사는 나머지까지만 (#252)
 * 요약 시도 1회 = 작성 > 검증 > 걸리면 고쳐 쓰기 1회 (ArticleSummaryHarness, 제공자 호출 최대 2회), 시도가 실패하면 시도 횟수 +1
 * 한 호출에 1건, 건별 격리 (그 건만 실패), 제공자 호출 실패는 기록 없이 틱 중단, 제목·본문은 로그에 남기지 않음
 */
@Slf4j
@Service
public class ArticleSummaryProcessService {

    // 원문 설명이 마지막으로 바뀐 뒤 다시 쓰기까지 기다리는 시간 (#153: NVD 수정은 받은 뒤 하루에 몰리고 같은 날 여러 번 고침)
    public static final Duration SUMMARY_REFRESH_SETTLE_DURATION = Duration.ofHours(6);

    private final ArticleSummarizer articleSummarizer;
    private final ArticleRepository articleRepository;
    private final ArticleSummaryResultRecorder articleSummaryResultRecorder;
    private final Clock clock;
    // 한 틱 건수(SUMMARY_BATCH_SIZE)·하루 호출 상한(SUMMARY_DAILY_LIMIT)을 틱마다 읽음 (설정 저장소 > 운영 설정)
    private final SystemConfigService systemConfigService;
    private final AiBudgetGuard aiBudgetGuard;
    // 오늘 사용량을 앱 상세(대기 사유)·관리자 화면에 알림
    private final ArticleSummaryUsageBoard articleSummaryUsageBoard;
    // 한 틱이 새 건을 시작할 수 있는 시간: 주기 작업이 스레드 하나를 나눠 써서 느린 응답이 수집·알림을 밀지 않게 함
    private final Duration tickBudget;
    // 호출 수를 센 서울 날짜와 그 날의 호출 수 (서버를 다시 띄우면 0부터, 주기 작업 스레드 하나만 씀)
    private LocalDate countedDate;
    private int countedCallCount;
    // 그 날 원문 변경으로 다시 쓴 기사 수 (countedDate 와 같은 날짜, #153)
    private int countedRefreshCount;
    // 그 날 평소 기사 몫·하루 상한에 처음 닿은 시각 (없으면 null)
    private Instant routineHoldStartedAt;
    private Instant dailyLimitReachedAt;

    public ArticleSummaryProcessService(ArticleSummarizer articleSummarizer, ArticleRepository articleRepository,
                                        ArticleSummaryResultRecorder articleSummaryResultRecorder, Clock clock,
                                        SystemConfigService systemConfigService, AiBudgetGuard aiBudgetGuard,
                                        ArticleSummaryUsageBoard articleSummaryUsageBoard,
                                        @Value("${secbrief.summary.tick-budget-seconds}") long tickBudgetSeconds) {
        this.articleSummarizer = articleSummarizer;
        this.articleRepository = articleRepository;
        this.articleSummaryResultRecorder = articleSummaryResultRecorder;
        this.clock = clock;
        this.systemConfigService = systemConfigService;
        this.aiBudgetGuard = aiBudgetGuard;
        this.articleSummaryUsageBoard = articleSummaryUsageBoard;
        this.tickBudget = Duration.ofSeconds(tickBudgetSeconds);
    }

    public SummaryProcessResult processPendingSummaries() {
        if (!articleSummarizer.isAvailable()) {
            log.info("[article summary] skipped : provider not configured, provider={}", articleSummarizer.getProviderCode());
            return new SummaryProcessResult(0, 0, true);
        }
        // 하루(서울 날짜) 제공자 호출 상한: 대기열이 한꺼번에 몰려도 AI 비용이 하루 상한을 넘지 않게 함 (남은 건은 다음 날)
        int dailyLimit = systemConfigService.getInt(ConfigKey.SUMMARY_DAILY_LIMIT);
        int remainingDailyCallCount = toRemainingDailyCallCount(dailyLimit);
        int routineCallLimit = dailyLimit - toHighPriorityReserveCallCount(dailyLimit);
        if (aiBudgetGuard.isBudgetExhausted()) {
            publishDailyUsage(dailyLimit, routineCallLimit, true);
            return new SummaryProcessResult(0, 0, true);
        }
        if (remainingDailyCallCount <= 0) {
            log.info("[article summary] skipped : daily limit reached, limit={}", dailyLimit);
            publishDailyUsage(dailyLimit, routineCallLimit, false);
            return new SummaryProcessResult(0, 0, false);
        }

        int batchSize = systemConfigService.getInt(ConfigKey.SUMMARY_BATCH_SIZE);
        List<Article> pendingArticles =
                articleRepository.findSummaryTargets(Limit.of(Math.min(batchSize, remainingDailyCallCount)));
        TickProgress tickProgress = new TickProgress(clock.instant().plus(tickBudget), dailyLimit, routineCallLimit);
        summarizeQueue(pendingArticles, tickProgress, false);
        // 새 기사 요약이 먼저, 남은 자리에 원문이 바뀐 기사 다시 쓰기 (#153, 평소 기사 몫 안에서)
        List<Article> refreshArticles = findRefreshTargets(batchSize - pendingArticles.size(), tickProgress);
        summarizeQueue(refreshArticles, tickProgress, true);
        publishDailyUsage(dailyLimit, routineCallLimit, false);

        int readCount = pendingArticles.size() + refreshArticles.size();
        if (readCount > 0) {
            log.info("[article summary] processed : provider={}, done={}, failed={}, read={}, refreshRead={}",
                    articleSummarizer.getProviderCode(), tickProgress.doneCount, tickProgress.failedCount, readCount,
                    refreshArticles.size());
        }
        return new SummaryProcessResult(tickProgress.doneCount, tickProgress.failedCount, false);
    }

    // 대기열 1개 처리: 시간 상한·그 기사가 쓸 수 있는 호출 상한을 넘기거나 제공자 장애면 멈춤 (고쳐 쓰기 때문에 건수보다 호출 수가 많을 수 있음)
    // 대기열이 먼저 할 기사부터라, 평소 기사 몫이 다 차면 다음 평소 기사에서 멈춤 (뒤에 먼저 할 기사가 없음)
    private void summarizeQueue(List<Article> articles, TickProgress tickProgress, boolean isRefreshQueue) {
        for (Article article : articles) {
            int remainingModelCallCount = toCallLimitFor(article, tickProgress, isRefreshQueue) - countedCallCount;
            if (tickProgress.isStopped || clock.instant().isAfter(tickProgress.deadline) || remainingModelCallCount <= 0) {
                tickProgress.isStopped = true;
                return;
            }
            SummaryStep step = summarizeAndRecord(article, remainingModelCallCount);
            if (step == SummaryStep.PROVIDER_FAILED) {
                tickProgress.isStopped = true;
                return;
            }
            if (isRefreshQueue && step != SummaryStep.SKIPPED) {
                countedRefreshCount++;
            }
            if (step == SummaryStep.DONE) {
                tickProgress.doneCount++;
            } else if (step == SummaryStep.FAILED) {
                tickProgress.failedCount++;
            }
        }
    }

    // 기사가 쓸 수 있는 하루 호출 상한: 먼저 할 새 기사는 전체, 그 밖(다시 쓰기 포함)은 평소 기사 몫까지
    private static int toCallLimitFor(Article article, TickProgress tickProgress, boolean isRefreshQueue) {
        if (!isRefreshQueue && article.isHighPriorityForSummary()) {
            return tickProgress.dailyLimit;
        }
        return tickProgress.routineCallLimit;
    }

    // 먼저 할 기사 몫 호출 수 = 하루 상한 x 비율 (내림)
    private int toHighPriorityReserveCallCount(int dailyLimit) {
        int reservePercent = systemConfigService.getInt(ConfigKey.SUMMARY_HIGH_PRIORITY_RESERVE_PERCENT);
        return dailyLimit * reservePercent / 100;
    }

    // 오늘 사용량 게시: 평소 기사 몫·하루 상한에 처음 닿은 시각을 남김 (로그 1줄씩, 운영 중 상한을 올려 다시 여유가 생기면 지움)
    private void publishDailyUsage(int dailyLimit, int routineCallLimit, boolean isAiBudgetExhausted) {
        if (countedCallCount < routineCallLimit) {
            routineHoldStartedAt = null;
        } else if (routineHoldStartedAt == null) {
            routineHoldStartedAt = clock.instant();
            log.info("[article summary] routine hold started : used={}, routineLimit={}, dailyLimit={}",
                    countedCallCount, routineCallLimit, dailyLimit);
        }
        if (countedCallCount < dailyLimit) {
            dailyLimitReachedAt = null;
        } else if (dailyLimitReachedAt == null) {
            dailyLimitReachedAt = clock.instant();
            log.info("[article summary] daily limit reached : used={}, dailyLimit={}", countedCallCount, dailyLimit);
        }
        articleSummaryUsageBoard.publish(new ArticleSummaryDailyUsage(countedDate, countedCallCount, dailyLimit,
                dailyLimit - routineCallLimit, routineHoldStartedAt, dailyLimitReachedAt, isAiBudgetExhausted));
    }

    // 다시 쓸 기사: 마지막 변경 뒤 6시간 지난 것, 한 틱 남은 자리·하루 상한(SUMMARY_REFRESH_DAILY_LIMIT) 안 (멈춘 틱·자리 없음은 빈 목록)
    private List<Article> findRefreshTargets(int remainingBatchSize, TickProgress tickProgress) {
        int remainingRefreshCount = systemConfigService.getInt(ConfigKey.SUMMARY_REFRESH_DAILY_LIMIT) - countedRefreshCount;
        int refreshLimit = Math.min(remainingBatchSize, remainingRefreshCount);
        if (tickProgress.isStopped || refreshLimit <= 0) {
            return List.of();
        }
        return articleRepository.findSummaryRefreshTargets(
                clock.instant().minus(SUMMARY_REFRESH_SETTLE_DURATION), Limit.of(refreshLimit));
    }

    /**
     * 기사 1건: 입력 확인 > 요약 시도(작성 > 검증 > 고쳐 쓰기) > 기록
     * 제공자 호출 실패는 기록 없이 틱 중단, 그 밖의 실패는 시도 횟수 +1
     */
    private SummaryStep summarizeAndRecord(Article article, int remainingModelCallCount) {
        String sourceText = article.getSummaryState().getSourceText();
        // 요약할 내용이 없는 입력 (비어 있음, 주소뿐): 제공자를 부르지 않고 실패로 세어 대기열에서 빠지게 함
        if (!SourceTextPolicy.isWorthSummarizing(sourceText, article.getTitle())) {
            return recordFailure(article.getId(), sourceText, "no source text");
        }
        ArticleSummaryAttempt attempt;
        try {
            attempt = ArticleSummaryHarness.attempt(articleSummarizer, toSummaryRequest(article, sourceText),
                    remainingModelCallCount);
        } catch (RuntimeException exception) {
            log.warn("[article summary] failed 502 : provider call failed, retry next tick : provider={}, cause={}",
                    articleSummarizer.getProviderCode(), exception.getClass().getSimpleName());
            return SummaryStep.PROVIDER_FAILED;
        }
        countedCallCount += attempt.modelCallCount();
        if (!attempt.isAccepted()) {
            // 검증 거부: 걸린 곳마다 1줄 (사유·걸린 글 조각만, 원문은 남기지 않음 #266)
            attempt.rejectionLogLines().forEach(rejectionLogLine ->
                    log.warn("[article summary] rejected : articleId={}, {}", article.getId(), rejectionLogLine));
            return recordFailure(article.getId(), sourceText, attempt.failureReason());
        }
        if (attempt.isRepairedBriefUsed()) {
            log.info("[article summary] repaired : articleId={}, cause={}", article.getId(),
                    attempt.firstDraftValidation().problems().get(0).reason());
        }
        try {
            boolean isRecorded = articleSummaryResultRecorder.recordSuccess(
                    article.getId(), sourceText, attempt.acceptedBrief());
            if (!isRecorded) {
                log.info("[article summary] skipped : source text changed while summarizing : articleId={}", article.getId());
            }
            return isRecorded ? SummaryStep.DONE : SummaryStep.SKIPPED;
        } catch (RuntimeException exception) {
            return recordFailure(article.getId(), sourceText, exception.getClass().getSimpleName());
        }
    }

    // 글 종류: 출처 코드·기사 종류·주제로 판정 (작성 안내를 고르는 기준)
    private static ArticleSummaryRequest toSummaryRequest(Article article, String sourceText) {
        return new ArticleSummaryRequest(article.getTitle(), article.getRegion(), article.getKind(),
                SummaryWritingKind.of(article.getSource().getCode(), article.getKind(), article.getAiAnalysisState().getTopic()), sourceText,
                article.getSourceFacts());
    }

    // 실패 기록마저 실패하면 다음 틱에 다시 (failureReason: 영어 고정 문구 또는 예외 종류)
    private SummaryStep recordFailure(Long articleId, String summarizedSourceText, String failureReason) {
        log.warn("[article summary] failed : articleId={}, cause={}", articleId, failureReason);
        try {
            articleSummaryResultRecorder.recordFailure(articleId, summarizedSourceText, failureReason);
        } catch (RuntimeException recordException) {
            log.error("[article summary] failure record failed : articleId={}", articleId);
        }
        return SummaryStep.FAILED;
    }

    // 오늘(서울 날짜) 남은 호출 수: 날짜가 바뀌면 0부터 다시 셈
    private int toRemainingDailyCallCount(int dailyLimit) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), SeoulCalendar.SEOUL);
        if (!today.equals(countedDate)) {
            countedDate = today;
            countedCallCount = 0;
            countedRefreshCount = 0;
            routineHoldStartedAt = null;
            dailyLimitReachedAt = null;
        }
        return dailyLimit - countedCallCount;
    }

    // 한 틱의 진행: 새 건 시작 기한, 하루 호출 상한, 평소 기사 몫, 멈춤 여부, 성공·실패 건수 (두 대기열이 이어서 씀)
    private static final class TickProgress {
        private final Instant deadline;
        private final int dailyLimit;
        private final int routineCallLimit;
        private boolean isStopped;
        private int doneCount;
        private int failedCount;

        private TickProgress(Instant deadline, int dailyLimit, int routineCallLimit) {
            this.deadline = deadline;
            this.dailyLimit = dailyLimit;
            this.routineCallLimit = routineCallLimit;
        }
    }

    private enum SummaryStep {
        DONE,
        // 그 건만 실패: 입력 없음, 거부·읽을 수 없는 응답, 검증 탈락(고쳐 쓴 글도 탈락), 기록 실패
        FAILED,
        // 요약하는 사이 입력이 바뀜: 기록하지 않음
        SKIPPED,
        // 제공자 장애 (기사 탓 아님): 기록 없이 틱 중단 (FAILED 로 굳지 않게 다음 틱에 다시)
        PROVIDER_FAILED
    }
}
