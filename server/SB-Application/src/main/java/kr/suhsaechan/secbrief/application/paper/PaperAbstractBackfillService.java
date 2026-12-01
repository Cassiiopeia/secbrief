package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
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
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.ExceptionLogText;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 초록 없음 논문 초록 다시 받기 (#221): 하루 상한 > 요약 대기 상한 > 다시 받을 수 있는 출처 > 대상 batch 건 > 건별 받기(요청 간격) > 기록
 * 다시 받을 수 있는 출처 = 켜짐 + 초록 사용 SUMMARIZE + 초록 받기 구현 있음 (NDSS 논문 페이지, IEEE S&P·ACM CCS arXiv·Crossref)
 * 요약 대기가 상한 이상이면 쉼 (보관하지 않는 학회 초록을 요약 전까지 오래 들고 있지 않게), 못 찾은 논문은 30일 뒤 다시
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
    private final RequestIntervalThrottle requestThrottle;
    private final Clock clock;
    private final int batchSize;
    private final int dailyLimit;
    private final int pendingCeiling;
    // 받기를 센 서울 날짜와 그 날 받은 수 (서버를 다시 띄우면 0부터)
    private LocalDate countedDate;
    private int countedFetchCount;

    @Autowired
    public PaperAbstractBackfillService(List<PaperAbstractFetcher> fetchers, SourceRepository sourceRepository,
            PaperRepository paperRepository, PaperAbstractFetchRecorder paperAbstractFetchRecorder, Clock clock,
            @Value("${secbrief.paper.abstract-backfill-batch-size}") int batchSize,
            @Value("${secbrief.paper.abstract-backfill-daily-limit}") int dailyLimit,
            @Value("${secbrief.paper.abstract-backfill-pending-ceiling}") int pendingCeiling,
            @Value("${secbrief.paper.abstract-backfill-request-interval-milliseconds}") long requestIntervalMilliseconds) {
        this(fetchers, sourceRepository, paperRepository, paperAbstractFetchRecorder, clock, batchSize, dailyLimit,
                pendingCeiling, new RequestIntervalThrottle(Duration.ofMillis(requestIntervalMilliseconds), clock, Thread::sleep));
    }

    // 간격 조절기를 정해 두는 테스트용
    PaperAbstractBackfillService(List<PaperAbstractFetcher> fetchers, SourceRepository sourceRepository,
            PaperRepository paperRepository, PaperAbstractFetchRecorder paperAbstractFetchRecorder, Clock clock,
            int batchSize, int dailyLimit, int pendingCeiling, RequestIntervalThrottle requestThrottle) {
        this.fetcherByFeedFormat = fetchers.stream()
                .collect(Collectors.toMap(PaperAbstractFetcher::supportedFeedFormat, Function.identity()));
        this.sourceRepository = sourceRepository;
        this.paperRepository = paperRepository;
        this.paperAbstractFetchRecorder = paperAbstractFetchRecorder;
        this.clock = clock;
        this.batchSize = batchSize;
        this.dailyLimit = dailyLimit;
        this.pendingCeiling = pendingCeiling;
        this.requestThrottle = requestThrottle;
    }

    /** @return 이번 틱에 초록을 채운 논문 수 */
    public synchronized int backfillMissingAbstracts() {
        int remainingDailyFetchCount = toRemainingDailyFetchCount();
        if (remainingDailyFetchCount <= 0) {
            return 0;
        }
        long pendingCount = paperRepository.countBySummaryStatus(PaperSummaryStatus.PENDING);
        if (pendingCount >= pendingCeiling) {
            log.debug("[paper abstract] skipped : pending={}, ceiling={}", pendingCount, pendingCeiling);
            return 0;
        }
        Map<Long, PaperAbstractFetcher> fetcherBySourceId = findRefetchableSourceFetchers();
        if (fetcherBySourceId.isEmpty()) {
            return 0;
        }
        List<Paper> targets = paperRepository.findAbstractFetchTargets(fetcherBySourceId.keySet(),
                clock.instant().minus(RETRY_INTERVAL), Limit.of(Math.min(batchSize, remainingDailyFetchCount)));
        int filledCount = 0;
        int notFoundCount = 0;
        int failedCount = 0;
        int consecutiveFailureCount = 0;
        // 건별 받기 (요청 간격, 연속 실패면 중단)
        for (Paper paper : targets) {
            requestThrottle.awaitTurn();
            countedFetchCount++;
            Optional<Boolean> isFilled = fetchAndRecord(paper, fetcherBySourceId.get(paper.getSource().getId()));
            if (isFilled.isEmpty()) {
                failedCount++;
                if (++consecutiveFailureCount >= MAXIMUM_CONSECUTIVE_FAILURE_COUNT) {
                    break;
                }
                continue;
            }
            consecutiveFailureCount = 0;
            filledCount += isFilled.get() ? 1 : 0;
            notFoundCount += isFilled.get() ? 0 : 1;
        }
        if (!targets.isEmpty()) {
            log.info("[paper abstract] backfilled : filled={}, notFound={}, failed={}, read={}", filledCount, notFoundCount,
                    failedCount, targets.size());
        }
        return filledCount;
    }

    /** 다시 받을 수 있는 출처의 논문인지 (관리자 상세 "초록 다시 받아 요약" 표시) */
    public boolean canRefetchAbstract(Paper paper) {
        return findFetcher(paper.getSource()).isPresent();
    }

    /**
     * 관리자 다시 요약: 논문 1건 초록 바로 다시 받기 (하루 상한과 별개, 요청 간격은 공유)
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

    // 오늘(서울 날짜) 남은 받기 수: 날짜가 바뀌면 0부터
    private int toRemainingDailyFetchCount() {
        LocalDate today = LocalDate.ofInstant(clock.instant(), SeoulCalendar.SEOUL);
        if (!today.equals(countedDate)) {
            countedDate = today;
            countedFetchCount = 0;
        }
        return dailyLimit - countedFetchCount;
    }
}
