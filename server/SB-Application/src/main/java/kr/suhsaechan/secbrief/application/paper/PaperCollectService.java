package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
import kr.suhsaechan.secbrief.advisory.entity.CollectRun;
import kr.suhsaechan.secbrief.advisory.entity.CollectRunCounts;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.paper.PaperDraft;
import kr.suhsaechan.secbrief.advisory.paper.PaperNormalizer;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveOutcome;
import kr.suhsaechan.secbrief.advisory.paper.PaperSaveService;
import kr.suhsaechan.secbrief.advisory.paper.PaperSourceItemRepository;
import kr.suhsaechan.secbrief.advisory.paper.collector.CollectedPaper;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperCollectOutcome;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperCollectRequest;
import kr.suhsaechan.secbrief.advisory.paper.collector.PaperCollector;
import kr.suhsaechan.secbrief.advisory.policy.ArticleNormalizer;
import kr.suhsaechan.secbrief.advisory.policy.CollectSchedulePolicy;
import kr.suhsaechan.secbrief.advisory.repository.CollectRunRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.collect.CollectRunRecorder;
import kr.suhsaechan.secbrief.application.collect.CollectRunResult;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.ExceptionLogText;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

/**
 * 논문 수집 유스케이스 (#193): 주기가 된 논문 출처 > 설정 확인(빠졌으면 건너뜀) > 수집 > 정규화 > 저장·병합 > 수집 기록(collect_run)
 * 출처는 차례로 수집 (논문 출처는 하루 1~4번이라 동시 실행 불필요), 한 출처 실패가 다른 출처를 막지 않음
 */
@Slf4j
@Service
public class PaperCollectService {

    private final Map<FeedFormat, PaperCollector> collectorByFeedFormat;
    private final SourceRepository sourceRepository;
    private final CollectRunRepository collectRunRepository;
    private final CollectRunRecorder collectRunRecorder;
    private final PaperSaveService paperSaveService;
    private final PaperSourceItemRepository paperSourceItemRepository;
    private final Clock clock;

    public PaperCollectService(List<PaperCollector> collectors, SourceRepository sourceRepository,
                               CollectRunRepository collectRunRepository, CollectRunRecorder collectRunRecorder,
                               PaperSaveService paperSaveService, PaperSourceItemRepository paperSourceItemRepository,
                               Clock clock) {
        this.collectorByFeedFormat = collectors.stream()
                .collect(Collectors.toMap(PaperCollector::supportedFeedFormat, Function.identity()));
        this.sourceRepository = sourceRepository;
        this.collectRunRepository = collectRunRepository;
        this.collectRunRecorder = collectRunRecorder;
        this.paperSaveService = paperSaveService;
        this.paperSourceItemRepository = paperSourceItemRepository;
        this.clock = clock;
    }

    /** 켜진 논문 출처 중 주기가 된 것을 차례로 수집 */
    public void collectDueSources() {
        for (Source source : sourceRepository.findAllByIsEnabledTrueOrderByIdAsc()) {
            if (!source.isPaperSource() || !isCollectDue(source)) {
                continue;
            }
            try {
                collectSource(source);
            } catch (RuntimeException exception) {
                // 기록 단계 자체가 실패한 경우 (DB 오류 등)
                log.error("[paper collect] failed 500 : source={}, code={}", source.getCode(),
                        exception.getClass().getSimpleName());
            }
        }
    }

    /** 출처의 빠진 관리자 설정 안내 (있으면 수집하지 않음, 관리자 논문 화면 "키 필요") */
    public Optional<String> findMissingSetting(Source source) {
        return Optional.ofNullable(collectorByFeedFormat.get(source.getFeedFormat()))
                .flatMap(PaperCollector::findMissingSetting);
    }

    /**
     * 출처 1곳 수집: 설정 확인 > 시작 기록 > 수집 > 변경 없으면 성공 기록 > 건별 저장 > 성공 기록 / 예외 시 실패 기록
     * 설정이 빠졌으면 수집 기록 없이 empty (실패가 쌓여 이상 감지가 울리지 않게)
     */
    public Optional<CollectRunResult> collectSource(Source source) {
        PaperCollector collector = findCollector(source.getFeedFormat());
        Optional<String> missingSetting = collector.findMissingSetting();
        if (missingSetting.isPresent()) {
            log.debug("[paper collect] skipped {} : setting missing", source.getCode());
            return Optional.empty();
        }
        Instant startedAt = clock.instant();
        Long runId = collectRunRecorder.start(source.getId(), startedAt);
        try {
            PaperCollectOutcome outcome = collector.collect(new PaperCollectRequest(source,
                    CollectSchedulePolicy.toCollectSince(source, startedAt), startedAt,
                    externalId -> paperSourceItemRepository.existsBySourceIdAndExternalId(source.getId(), externalId)));
            if (outcome.isNotModified()) {
                collectRunRecorder.finishSuccess(runId, source.getId(), clock.instant(), CollectRunCounts.notModified(),
                        outcome.feedValidators());
                return Optional.of(new CollectRunResult(CollectStatus.SUCCESS, 0, null));
            }
            PaperSaveCounts saveCounts = saveAll(source, outcome.papers(), startedAt);
            collectRunRecorder.finishSuccess(runId, source.getId(), clock.instant(),
                    saveCounts.toCollectRunCounts(), outcome.feedValidators());
            log.info("[paper collect] collected {} : fetched={}, new={}, merged={}, rejected={}", source.getCode(),
                    saveCounts.fetchedCount(), saveCounts.createdCount(), saveCounts.mergedCount(), saveCounts.rejectedCount());
            return Optional.of(new CollectRunResult(CollectStatus.SUCCESS, saveCounts.createdCount(), null));
        } catch (RuntimeException exception) {
            return Optional.of(recordFailure(runId, source, exception));
        }
    }

    // 주기 판정은 마지막 시도 시작 시각 기준 (기사 수집과 같은 규칙)
    private boolean isCollectDue(Source source) {
        Instant lastAttemptStartedAt = collectRunRepository.findTopBySourceIdOrderByStartedAtDesc(source.getId())
                .map(CollectRun::getStartedAt)
                .orElse(null);
        return CollectSchedulePolicy.isCollectDue(lastAttemptStartedAt, source.getIntervalMinutes(), clock.instant());
    }

    // 초록 사용 범위 적용 > 정규화 (실패는 셈) > 건별 저장 (같은 항목이 동시에 들어와 유일 제약에 걸리면 중복으로 셈)
    private PaperSaveCounts saveAll(Source source, List<CollectedPaper> collectedPapers, Instant collectedAt) {
        PaperAbstractUse paperAbstractUse = source.toPaperAbstractUse();
        List<PaperDraft> drafts = collectedPapers.stream()
                .map(collectedPaper -> toAllowedAbstract(collectedPaper, paperAbstractUse))
                .map(collectedPaper -> PaperNormalizer.normalize(collectedPaper, collectedAt))
                .flatMap(Optional::stream)
                .toList();
        int createdCount = 0;
        int mergedCount = 0;
        int duplicateCount = 0;
        for (PaperDraft draft : drafts) {
            PaperSaveOutcome outcome = saveOrCountAsDuplicate(source, draft, collectedAt);
            switch (outcome) {
                case CREATED -> createdCount++;
                case MERGED -> mergedCount++;
                case DUPLICATE -> duplicateCount++;
            }
        }
        return new PaperSaveCounts(collectedPapers.size(), collectedPapers.size() - drafts.size(), duplicateCount,
                createdCount, mergedCount);
    }

    // 이용 조건 밖 초록은 받자마자 버림 (저장·해시·요약 입력 모두 안 함)
    private static CollectedPaper toAllowedAbstract(CollectedPaper collectedPaper, PaperAbstractUse paperAbstractUse) {
        if (collectedPaper.abstractText() == null || paperAbstractUse.isAbstractUsable(collectedPaper.contentLicenseUrl())) {
            return collectedPaper;
        }
        return collectedPaper.withAbstractText(null);
    }

    private PaperSaveOutcome saveOrCountAsDuplicate(Source source, PaperDraft draft, Instant collectedAt) {
        try {
            return paperSaveService.saveOrMerge(source, draft, collectedAt);
        } catch (DataIntegrityViolationException exception) {
            return PaperSaveOutcome.DUPLICATE;
        }
    }

    private PaperCollector findCollector(FeedFormat feedFormat) {
        return Optional.ofNullable(collectorByFeedFormat.get(feedFormat))
                .orElseThrow(() -> new CustomException(ErrorCode.INTERNAL_SERVER_ERROR, "no paper collector for " + feedFormat));
    }

    // 실패 기록: CustomException 이면 그 코드, 아니면 EXTERNAL_API_ERROR (출처 마지막 수집 시각·검증값 유지)
    private CollectRunResult recordFailure(Long runId, Source source, RuntimeException exception) {
        ErrorCode errorCode = exception instanceof CustomException customException
                ? customException.getErrorCode()
                : ErrorCode.EXTERNAL_API_ERROR;
        collectRunRecorder.finishFailed(runId, source.getId(), clock.instant(), errorCode.name(),
                ArticleNormalizer.toSanitizedErrorMessage(exception.getMessage()),
                FeedHttpClient.findHttpStatusInFailureMessage(exception.getMessage()));
        log.warn("[paper collect] failed {} : source={}, code={}, cause={}", errorCode.getStatus().value(),
                source.getCode(), errorCode.name(), ExceptionLogText.toLogCause(exception));
        return new CollectRunResult(CollectStatus.FAILED, 0, errorCode.name());
    }

    /** 저장 결과 건수 5개: 받은 논문, 정규화 실패, 이미 있음, 새 논문, 다른 출처 논문에 합침 */
    record PaperSaveCounts(int fetchedCount, int rejectedCount, int duplicateCount, int createdCount, int mergedCount) {

        CollectRunCounts toCollectRunCounts() {
            return new CollectRunCounts(fetchedCount, rejectedCount, duplicateCount, createdCount, mergedCount,
                    CollectRunCounts.HTTP_STATUS_OK);
        }
    }
}
