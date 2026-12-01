package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.collector.RequestIntervalThrottle;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
import kr.suhsaechan.secbrief.advisory.paper.PaperSummaryStatus;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperAbstractFetchTarget;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperAbstractFetcher;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.ExceptionLogText;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 초록 없음 논문 초록 다시 받기 (#221, #225): 상태 판정(꺼짐·하루 상한·요약 대기·대상 없음) > 대상 batch 건 > 건별 받기(요청 간격) > 기록
 * 다시 받을 수 있는 출처 = 켜짐 + 초록 사용 SUMMARIZE + 초록 받기 구현 있음 (NDSS 논문 페이지, IEEE S&P·ACM CCS arXiv·Crossref)
 * 건수·하루 상한·요약 대기 상한은 관리자 설정 PAPER_ABSTRACT_BACKFILL_*, 오늘 처리 수는 DB 시도 시각으로 셈, 못 찾은 논문은 30일 뒤 다시
 */
@Slf4j
@Service
public class PaperAbstractBackfillService {

    // 못 찾은 논문 다시 시도 간격 (arXiv 에 늦게 올라오는 논문 대비)
    static final Duration RETRY_INTERVAL = Duration.ofDays(30);
    // 연속 요청 실패가 이만큼이면 이번 틱 중단 (출처 장애)
    static final int MAXIMUM_CONSECUTIVE_FAILURE_COUNT = 3;

    private final Map<FeedFormat, PaperAbstractFetcher> fetcherByFeedFormat;
    private final SourceRepository sourceRepository;
    private final PaperRepository paperRepository;
    private final PaperAbstractFetchRecorder paperAbstractFetchRecorder;
    private final SystemConfigService systemConfigService;
    private final RequestIntervalThrottle requestThrottle;
    private final Clock clock;
    // 한 틱이 새 논문을 시작할 수 있는 시간 (건수를 키워도 주기 작업 스레드를 오래 붙잡지 않게)
    private final Duration tickBudget;
    // 마지막으로 로그에 남긴 상태 (바뀔 때만 info 로그, 서버를 다시 띄우면 첫 틱에 한 번 남김)
    private volatile PaperAbstractBackfillState lastLoggedState;

    @Autowired
    public PaperAbstractBackfillService(List<PaperAbstractFetcher> fetchers, SourceRepository sourceRepository,
            PaperRepository paperRepository, PaperAbstractFetchRecorder paperAbstractFetchRecorder,
            SystemConfigService systemConfigService, Clock clock,
            @Value("${secbrief.paper.abstract-backfill-tick-budget-seconds}") long tickBudgetSeconds,
            @Value("${secbrief.paper.abstract-backfill-request-interval-milliseconds}") long requestIntervalMilliseconds) {
        this(fetchers, sourceRepository, paperRepository, paperAbstractFetchRecorder, systemConfigService, clock,
                Duration.ofSeconds(tickBudgetSeconds),
                new RequestIntervalThrottle(Duration.ofMillis(requestIntervalMilliseconds), clock, Thread::sleep));
    }

    // 간격 조절기를 정해 두는 테스트용
    PaperAbstractBackfillService(List<PaperAbstractFetcher> fetchers, SourceRepository sourceRepository,
            PaperRepository paperRepository, PaperAbstractFetchRecorder paperAbstractFetchRecorder,
            SystemConfigService systemConfigService, Clock clock, Duration tickBudget, RequestIntervalThrottle requestThrottle) {
        this.fetcherByFeedFormat = fetchers.stream()
                .collect(Collectors.toMap(PaperAbstractFetcher::supportedFeedFormat, Function.identity()));
        this.sourceRepository = sourceRepository;
        this.paperRepository = paperRepository;
        this.paperAbstractFetchRecorder = paperAbstractFetchRecorder;
        this.systemConfigService = systemConfigService;
        this.clock = clock;
        this.tickBudget = tickBudget;
        this.requestThrottle = requestThrottle;
    }

    /** @return 이번 틱에 초록을 채운 논문 수 */
    public synchronized int backfillMissingAbstracts() {
        Map<Long, PaperAbstractFetcher> fetcherBySourceId = findRefetchableSourceFetchers();
        PaperAbstractBackfillStatus status = loadStatus(fetcherBySourceId);
        logIfStateChanged(status);
        if (!status.state().isFetching()) {
            return 0;
        }
        int batchSize = systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_BATCH_SIZE);
        List<Paper> targets = paperRepository.findAbstractFetchTargets(fetcherBySourceId.keySet(),
                clock.instant().minus(RETRY_INTERVAL), Limit.of((int) Math.min(batchSize, status.remainingDailyFetchCount())));
        return fetchTargets(targets, fetcherBySourceId, status.remainingPendingRoom());
    }

    /** 관리자 논문 화면 상태 한 줄 (틱과 같은 판정, 받기는 하지 않음) */
    public PaperAbstractBackfillStatus loadStatus() {
        return loadStatus(findRefetchableSourceFetchers());
    }

    /** 다시 받을 수 있는 출처의 논문인지 (관리자 상세 "초록 다시 받아 요약" 표시) */
    public boolean canRefetchAbstract(Paper paper) {
        return findFetcher(paper.getSource()).isPresent();
    }

    /**
     * 관리자 다시 요약: 논문 1건 초록 바로 다시 받기 (하루 상한에 막히지 않음, 시도는 오늘 처리 수에 셈, 요청 간격은 공유)
     * @return 초록을 채웠는지 (출처가 다시 받을 수 없거나 못 찾으면 false)
     */
    public boolean refetchAbstract(Paper paper) {
        Optional<PaperAbstractFetcher> fetcher = findFetcher(paper.getSource());
        if (fetcher.isEmpty()) {
            return false;
        }
        requestThrottle.awaitTurn();
        return fetchAndRecord(paper, fetcher.get()).orElse(false);
    }

    // 건별 받기 (요청 간격), 멈춤 조건 3개: 틱 시간 상한, 요약 대기 상한까지 채움, 연속 실패
    private int fetchTargets(List<Paper> targets, Map<Long, PaperAbstractFetcher> fetcherBySourceId, long pendingRoom) {
        Instant tickStartedAt = clock.instant();
        Instant deadline = tickStartedAt.plus(tickBudget);
        int filledCount = 0;
        int notFoundCount = 0;
        int failedCount = 0;
        int consecutiveFailureCount = 0;
        String stopReason = "done";
        for (Paper paper : targets) {
            if (filledCount >= pendingRoom) {
                stopReason = "pendingCeiling";
                break;
            }
            // 차례를 기다린 뒤 시각으로 판정 (상한 뒤에 새 요청을 시작하지 않게)
            requestThrottle.awaitTurn();
            if (clock.instant().isAfter(deadline)) {
                stopReason = "tickBudget";
                break;
            }
            Optional<Boolean> isFilled = fetchAndRecord(paper, fetcherBySourceId.get(paper.getSource().getId()));
            if (isFilled.isEmpty()) {
                failedCount++;
                if (++consecutiveFailureCount >= MAXIMUM_CONSECUTIVE_FAILURE_COUNT) {
                    stopReason = "consecutiveFailures";
                    break;
                }
                continue;
            }
            consecutiveFailureCount = 0;
            filledCount += isFilled.get() ? 1 : 0;
            notFoundCount += isFilled.get() ? 0 : 1;
        }
        if (!targets.isEmpty()) {
            log.info("[paper abstract] backfilled : filled={}, notFound={}, failed={}, read={}, stop={}, elapsedSeconds={}",
                    filledCount, notFoundCount, failedCount, targets.size(), stopReason,
                    Duration.between(tickStartedAt, clock.instant()).toSeconds());
        }
        return filledCount;
    }

    // 받기 > 기록 (못 찾음도 시도 시각 남김), 요청 실패도 시도 시각을 남겨 같은 논문이 대기열 앞을 막지 않게
    // @return 채움 true, 못 찾음 false, 요청 실패 empty
    private Optional<Boolean> fetchAndRecord(Paper paper, PaperAbstractFetcher fetcher) {
        PaperAbstractFetchTarget target = new PaperAbstractFetchTarget(paper.getTitle(), paper.getLandingUrl(), paper.getDoi());
        try {
            String fetchedAbstractText = fetcher.fetchAbstractText(target).orElse(null);
            return Optional.of(paperAbstractFetchRecorder.recordFetchedAbstract(paper.getId(), fetchedAbstractText));
        } catch (CustomException exception) {
            log.warn("[paper abstract] fetch failed : paperId={}, source={}, cause={}", paper.getId(),
                    paper.getSource().getCode(), ExceptionLogText.toLogCause(exception));
            paperAbstractFetchRecorder.recordFetchedAbstract(paper.getId(), null);
            return Optional.empty();
        }
    }

    // 상태 판정 (꺼짐 > 하루 상한 > 요약 대기 > 대상 없음 > 받는 중), 숫자는 설정·DB 에서 매번 읽음
    private PaperAbstractBackfillStatus loadStatus(Map<Long, PaperAbstractFetcher> fetcherBySourceId) {
        Instant now = clock.instant();
        int dailyLimit = systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_DAILY_LIMIT);
        int pendingCeiling = systemConfigService.getInt(ConfigKey.PAPER_ABSTRACT_BACKFILL_PENDING_CEILING);
        long todayFetchCount = paperRepository.countByAbstractFetchAttemptedAtGreaterThanEqual(SeoulCalendar.startOfToday(now));
        long pendingSummaryCount = paperRepository.countBySummaryStatus(PaperSummaryStatus.PENDING);
        long remainingTargetCount = fetcherBySourceId.isEmpty()
                ? 0
                : paperRepository.countAbstractFetchTargets(fetcherBySourceId.keySet(), now.minus(RETRY_INTERVAL));
        PaperAbstractBackfillState state;
        if (dailyLimit <= 0) {
            state = PaperAbstractBackfillState.DISABLED;
        } else if (todayFetchCount >= dailyLimit) {
            state = PaperAbstractBackfillState.DAILY_LIMIT_REACHED;
        } else if (pendingSummaryCount >= pendingCeiling) {
            state = PaperAbstractBackfillState.WAITING_FOR_SUMMARY;
        } else if (remainingTargetCount == 0) {
            state = PaperAbstractBackfillState.NO_TARGET;
        } else {
            state = PaperAbstractBackfillState.RUNNING;
        }
        return new PaperAbstractBackfillStatus(state, todayFetchCount, dailyLimit, pendingSummaryCount, pendingCeiling,
                remainingTargetCount);
    }

    // 상태가 바뀐 틱에만 info 로그 (쉬는 이유를 남기되 10분마다 같은 줄을 반복하지 않게)
    private void logIfStateChanged(PaperAbstractBackfillStatus status) {
        if (status.state() == lastLoggedState) {
            return;
        }
        log.info("[paper abstract] state changed : {} -> {}, today={}/{}, pending={}/{}, remaining={}",
                lastLoggedState == null ? "none" : lastLoggedState, status.state(), status.todayFetchCount(),
                status.dailyLimit(), status.pendingSummaryCount(), status.pendingCeiling(), status.remainingTargetCount());
        lastLoggedState = status.state();
    }

    // 켜진 논문 출처 중 다시 받을 수 있는 출처 > 그 출처의 받기 구현
    private Map<Long, PaperAbstractFetcher> findRefetchableSourceFetchers() {
        return sourceRepository.findAllByIsEnabledTrueOrderByIdAsc().stream()
                .filter(Source::isPaperSource)
                .flatMap(source -> findFetcher(source).stream().map(fetcher -> Map.entry(source.getId(), fetcher)))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }

    private Optional<PaperAbstractFetcher> findFetcher(Source source) {
        if (!source.toPaperAbstractUse().canRefetchAbstract()) {
            return Optional.empty();
        }
        return Optional.ofNullable(fetcherByFeedFormat.get(source.getFeedFormat()));
    }
}
