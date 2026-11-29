package kr.suhsaechan.secbrief.application.sourcechange;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheck;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckCounts;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckKind;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckRepository;
import kr.suhsaechan.secbrief.advisory.collector.CollectedArticle;
import kr.suhsaechan.secbrief.advisory.collector.NvdCveRecord;
import kr.suhsaechan.secbrief.advisory.collector.NvdDateWindowKind;
import kr.suhsaechan.secbrief.advisory.collector.NvdRecordReader;
import kr.suhsaechan.secbrief.advisory.collector.NvdResponseParser;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.collect.ArticleCollectService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * NVD 변경 추적 (#153, 토큰 0): 범위 정하기 > NVD 페이지 읽기 > 페이지마다 우리 CVE 대조(사실 값·철회·설명) + 게시 뒤 9.0 이상이 된 최근 CVE 저장 > 실행 기록
 * 범위: 직전 성공 범위 끝 - 1시간 ~ 지금(마지막 수정일), 성공 기록이 없거나 120일 넘었으면 가장 오래된 NVD 기사 게시일 - 1일 ~ 지금(게시일)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NvdChangeTrackService {

    // 직전 범위와 겹쳐 읽는 시간 (NVD 반영 지연으로 경계에 걸린 수정 누락 방지, 같은 수정은 수정 시각으로 한 번만 반영)
    public static final Duration WINDOW_OVERLAP = Duration.ofHours(1);
    // 첫 대조 범위를 가장 오래된 기사 게시일보다 앞당기는 시간
    public static final Duration BACKFILL_MARGIN = Duration.ofDays(1);
    // 게시 뒤 9.0 이상이 된 CVE 를 새 기사로 받는 게시일 범위 (오래된 CVE 의 재채점으로 목록이 채워지지 않게)
    public static final Duration LATE_CRITICAL_PUBLISHED_WITHIN = Duration.ofDays(30);
    private static final List<SourceChangeCheckKind> NVD_CHECK_KINDS =
            List.of(SourceChangeCheckKind.NVD_BACKFILL, SourceChangeCheckKind.NVD_MODIFIED);

    private final NvdRecordReader nvdRecordReader;
    private final NvdRecordApplier nvdRecordApplier;
    private final ArticleRepository articleRepository;
    private final SourceRepository sourceRepository;
    private final SourceChangeCheckRepository sourceChangeCheckRepository;
    private final ArticleCollectService articleCollectService;
    private final Clock clock;

    /**
     * 추적 1번: NVD 출처가 꺼졌거나 없으면 건너뜀, 실패하면 실패 기록 (범위를 넘기지 않아 다음 틱에 같은 시작부터)
     */
    public Optional<SourceChangeCheck> trackChanges() {
        Optional<Source> nvdSource = sourceRepository.findByCode(SourceCode.NVD).filter(Source::isEnabled);
        if (nvdSource.isEmpty()) {
            log.info("[source change] skipped : nvd source disabled");
            return Optional.empty();
        }
        Instant now = clock.instant();
        Optional<TrackWindow> window = decideWindow(now);
        if (window.isEmpty()) {
            log.info("[source change] skipped : no nvd articles to compare");
            return Optional.empty();
        }
        SourceChangeCheck check = sourceChangeCheckRepository.save(
                SourceChangeCheck.start(window.get().checkKind(), window.get().start(), now, now));
        TrackTally tally = new TrackTally();
        try {
            int readCount = nvdRecordReader.readRecords(nvdSource.get().getFeedUrl(), window.get().dateWindowKind(),
                    window.get().start(), now, records -> applyPage(records, nvdSource.get(), now, tally));
            check.finishSuccess(tally.toCounts(readCount), clock.instant());
            log.info("[source change] nvd checked : kind={}, read={}, changed={}, created={}, withdrawn={}, refreshRequested={}, refreshSkipped={}",
                    check.getCheckKind(), readCount, tally.changedArticleCount, tally.createdArticleCount,
                    tally.withdrawnCount, tally.refreshRequestedCount, tally.refreshSkippedCount);
        } catch (RuntimeException exception) {
            ErrorCode errorCode = exception instanceof CustomException customException
                    ? customException.getErrorCode()
                    : ErrorCode.EXTERNAL_API_ERROR;
            check.finishFailed(tally.toCounts(tally.readCount), errorCode.name(), clock.instant());
            log.warn("[source change] failed {} : kind={}, code={}", errorCode.getStatus().value(),
                    check.getCheckKind(), errorCode.name());
        }
        return Optional.of(sourceChangeCheckRepository.save(check));
    }

    // 범위: 직전 성공 끝이 120일 안이면 수정일 범위, 아니면 게시일 범위 (NVD 기사가 없으면 비어 있음)
    private Optional<TrackWindow> decideWindow(Instant now) {
        Instant earliestAllowedStart = now.minus(NvdRecordReader.MAXIMUM_WINDOW).plus(WINDOW_OVERLAP);
        Optional<Instant> lastSuccessEnd = sourceChangeCheckRepository
                .findTopByCheckKindInAndStatusOrderByWindowEndDesc(NVD_CHECK_KINDS, CollectStatus.SUCCESS)
                .map(SourceChangeCheck::getWindowEnd)
                .filter(windowEnd -> windowEnd.minus(WINDOW_OVERLAP).isAfter(earliestAllowedStart));
        if (lastSuccessEnd.isPresent()) {
            return Optional.of(new TrackWindow(SourceChangeCheckKind.NVD_MODIFIED, NvdDateWindowKind.LAST_MODIFIED,
                    lastSuccessEnd.get().minus(WINDOW_OVERLAP)));
        }
        Instant earliestPublishedAt = articleRepository.findEarliestPublishedAtBySourceCode(SourceCode.NVD);
        if (earliestPublishedAt == null) {
            return Optional.empty();
        }
        Instant backfillStart = earliestPublishedAt.minus(BACKFILL_MARGIN);
        return Optional.of(new TrackWindow(SourceChangeCheckKind.NVD_BACKFILL, NvdDateWindowKind.PUBLISHED,
                backfillStart.isAfter(earliestAllowedStart) ? backfillStart : earliestAllowedStart));
    }

    // 페이지 1개: 우리 기사 묶음 조회 > NVD 기사는 대조, 없거나 KEV·GHSA 행이면 최근 9.0 이상만 수집 저장 경로로
    private void applyPage(List<NvdCveRecord> records, Source nvdSource, Instant now, TrackTally tally) {
        tally.readCount += records.size();
        Map<String, Article> articleByCveId = articleRepository.findByCveIdIn(
                        records.stream().map(NvdCveRecord::cveId).toList()).stream()
                .collect(Collectors.toMap(Article::getCveId, Function.identity()));
        List<CollectedArticle> lateCriticalArticles = new ArrayList<>();
        for (NvdCveRecord record : records) {
            Article article = articleByCveId.get(record.cveId());
            if (article != null && SourceCode.NVD.equals(article.getSource().getCode())) {
                tally.add(nvdRecordApplier.apply(article.getId(), record, nvdSource, now));
            } else if (isLateCritical(record, now)) {
                lateCriticalArticles.add(NvdResponseParser.toCollectedArticle(record));
            }
        }
        if (!lateCriticalArticles.isEmpty()) {
            tally.createdArticleCount += articleCollectService
                    .saveCollectedArticles(nvdSource, lateCriticalArticles, now).createdCount();
        }
    }

    // 게시 뒤 9.0 이상이 된 최근 CVE (철회 제외)
    private static boolean isLateCritical(NvdCveRecord record, Instant now) {
        return NvdResponseParser.isCriticalRecord(record) && !record.isRejected()
                && !record.publishedAt().isBefore(now.minus(LATE_CRITICAL_PUBLISHED_WITHIN));
    }

    // 범위 1개: 기록 종류, NVD 질의 종류, 시작 (끝은 지금)
    private record TrackWindow(SourceChangeCheckKind checkKind, NvdDateWindowKind dateWindowKind, Instant start) {
    }

    // 실행 1번의 건수 (페이지마다 더함)
    private static final class TrackTally {
        private int readCount;
        private int changedArticleCount;
        private int createdArticleCount;
        private int withdrawnCount;
        private int refreshRequestedCount;
        private int refreshSkippedCount;

        private void add(NvdRecordApplyResult result) {
            changedArticleCount += result.hasVisibleChange() ? 1 : 0;
            withdrawnCount += result.isNewlyWithdrawn() ? 1 : 0;
            refreshRequestedCount += result.isRefreshRequested() ? 1 : 0;
            refreshSkippedCount += result.isRefreshSkipped() ? 1 : 0;
        }

        private SourceChangeCheckCounts toCounts(int finalReadCount) {
            return new SourceChangeCheckCounts(finalReadCount, changedArticleCount, createdArticleCount, withdrawnCount,
                    refreshRequestedCount, refreshSkippedCount);
        }
    }
}
