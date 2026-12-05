package kr.suhsaechan.secbrief.application.sourcechange;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheck;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckCounts;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckKind;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckRepository;
import kr.suhsaechan.secbrief.advisory.collector.NvdCveRecord;
import kr.suhsaechan.secbrief.advisory.collector.NvdDateWindowKind;
import kr.suhsaechan.secbrief.advisory.collector.NvdRecordReader;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * NVD 영향 버전 범위 사실 값 1회 채우기 (#286, AI 안 씀): 가장 오래된 NVD 기사 게시일 ~ 지금을 120일씩 > 우리 NVD 기사만 교체
 * 성공 기록이 있으면 하지 않음, 실패·중단하면 다음 틱이 마지막으로 반영한 페이지 다음부터 (같은 값은 바꾸지 않아 겹쳐 읽어도 같음)
 * 변경 이력·화면 변경·알림 없음
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NvdVersionRangeBackfillService {

    private final NvdRecordReader nvdRecordReader;
    private final NvdVersionRangeWriter nvdVersionRangeWriter;
    private final ArticleRepository articleRepository;
    private final SourceRepository sourceRepository;
    private final SourceChangeCheckRepository sourceChangeCheckRepository;
    private final Clock clock;

    public void backfillOnce() {
        if (sourceChangeCheckRepository.findTopByCheckKindInAndStatusOrderByWindowEndDesc(
                List.of(SourceChangeCheckKind.NVD_VERSION_RANGE), CollectStatus.SUCCESS).isPresent()) {
            return;
        }
        Source nvdSource = sourceRepository.findByCode(SourceCode.NVD).filter(Source::isEnabled).orElse(null);
        Instant earliestPublishedAt = articleRepository.findEarliestPublishedAtBySourceCode(SourceCode.NVD);
        if (nvdSource == null || earliestPublishedAt == null) {
            return;
        }
        SourceChangeCheck check = sourceChangeCheckRepository.save(startCheck(earliestPublishedAt));
        Tally tally = new Tally();
        try {
            readFromCheckpoint(nvdSource, check, tally);
            check.finishSuccess(tally.toCounts(), clock.instant());
            log.info("[nvd version] backfilled : read={}, changed={}", tally.readCount, tally.changedCount);
        } catch (RuntimeException exception) {
            ErrorCode errorCode = exception instanceof CustomException customException
                    ? customException.getErrorCode()
                    : ErrorCode.EXTERNAL_API_ERROR;
            check.finishFailed(tally.toCounts(), errorCode.name(), clock.instant());
            log.warn("[nvd version] failed {} : code={}", errorCode.getStatus().value(), errorCode.name());
        }
        sourceChangeCheckRepository.save(check);
    }

    // 새 실행: 남은 위치가 있으면 같은 전체 범위의 그 위치부터 (범위 끝이 같아야 페이지 번호가 맞음), 없으면 처음부터
    private SourceChangeCheck startCheck(Instant earliestPublishedAt) {
        Instant now = clock.instant();
        return sourceChangeCheckRepository
                .findTopByCheckKindAndResumeWindowStartIsNotNullOrderByIdDesc(SourceChangeCheckKind.NVD_VERSION_RANGE)
                .map(previous -> toCheck(previous.getWindowStart(), previous.getWindowEnd(),
                        previous.getResumeWindowStart(), previous.getResumeStartIndex(), now))
                .orElseGet(() -> {
                    Instant start = earliestPublishedAt.minus(NvdChangeTrackService.BACKFILL_MARGIN);
                    return toCheck(start, now, start, 0, now);
                });
    }

    private static SourceChangeCheck toCheck(Instant windowStart, Instant windowEnd, Instant resumeWindowStart,
                                             int resumeStartIndex, Instant startedAt) {
        SourceChangeCheck check = SourceChangeCheck.start(SourceChangeCheckKind.NVD_VERSION_RANGE, windowStart, windowEnd,
                startedAt);
        check.keepCheckpoint(resumeWindowStart, resumeStartIndex);
        return check;
    }

    // NVD 날짜 범위 상한(120일)씩, 페이지를 반영할 때마다 다음 위치 저장
    private void readFromCheckpoint(Source nvdSource, SourceChangeCheck check, Tally tally) {
        Instant windowStart = check.getResumeWindowStart();
        int startIndex = check.getResumeStartIndex();
        while (windowStart.isBefore(check.getWindowEnd())) {
            Instant pageWindowStart = windowStart;
            Instant nextWindowStart = windowStart.plus(NvdRecordReader.MAXIMUM_WINDOW);
            Instant windowEnd = nextWindowStart.isBefore(check.getWindowEnd()) ? nextWindowStart : check.getWindowEnd();
            nvdRecordReader.readRecordPages(nvdSource.getFeedUrl(), NvdDateWindowKind.PUBLISHED, windowStart, windowEnd,
                    startIndex, page -> {
                        applyPage(page.records(), tally);
                        if (page.hasNextPage()) {
                            saveCheckpoint(check, pageWindowStart, page.startIndex() + page.resultsPerPage());
                        }
                    });
            windowStart = nextWindowStart;
            startIndex = 0;
            saveCheckpoint(check, windowStart, startIndex);
        }
    }

    private void saveCheckpoint(SourceChangeCheck check, Instant resumeWindowStart, int resumeStartIndex) {
        check.keepCheckpoint(resumeWindowStart, resumeStartIndex);
        sourceChangeCheckRepository.save(check);
    }

    private void applyPage(List<NvdCveRecord> records, Tally tally) {
        tally.readCount += records.size();
        Map<String, Article> articleByCveId = articleRepository.findByCveIdIn(
                        records.stream().map(NvdCveRecord::cveId).toList()).stream()
                .collect(Collectors.toMap(Article::getCveId, Function.identity()));
        for (NvdCveRecord record : records) {
            Article article = articleByCveId.get(record.cveId());
            if (article != null && SourceCode.NVD.equals(article.getSource().getCode())
                    && nvdVersionRangeWriter.write(article.getId(), record)) {
                tally.changedCount++;
            }
        }
    }

    // 실행 1번의 건수
    private static final class Tally {
        private int readCount;
        private int changedCount;

        private SourceChangeCheckCounts toCounts() {
            return new SourceChangeCheckCounts(readCount, changedCount, 0, 0, 0, 0);
        }
    }
}
