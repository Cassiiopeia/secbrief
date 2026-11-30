package kr.suhsaechan.secbrief.application.sourcechange;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheck;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckCounts;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckKind;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckRepository;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.epss.EpssApiClient;
import kr.suhsaechan.secbrief.advisory.epss.EpssScore;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * EPSS 받기 (#153, 토큰 0): 직전 성공 12시간 안이면 건너뜀 > CVE 있는 기사(철회 제외) 100건씩 FIRST API > 묶음마다 반영 > 실행 기록
 * FIRST 는 하루 1번 갱신: 12시간 간격이면 하루 최대 2번, 우리 CVE 1,500건 기준 하루 30번 안팎 요청
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EpssRefreshService {

    // 다시 받기까지 기다리는 시간
    public static final Duration REFRESH_INTERVAL = Duration.ofHours(12);
    private static final List<SourceChangeCheckKind> EPSS_CHECK_KINDS = List.of(SourceChangeCheckKind.EPSS);

    private final EpssApiClient epssApiClient;
    private final EpssScoreRecorder epssScoreRecorder;
    private final ArticleRepository articleRepository;
    private final SourceChangeCheckRepository sourceChangeCheckRepository;
    private final Clock clock;

    public Optional<SourceChangeCheck> refreshScores() {
        Instant now = clock.instant();
        boolean isRecentlyRefreshed = sourceChangeCheckRepository
                .findTopByCheckKindInAndStatusOrderByWindowEndDesc(EPSS_CHECK_KINDS, CollectStatus.SUCCESS)
                .map(check -> check.getWindowEnd().isAfter(now.minus(REFRESH_INTERVAL)))
                .orElse(false);
        if (isRecentlyRefreshed) {
            return Optional.empty();
        }
        List<String> cveIds = articleRepository.findEpssTargetCveIds();
        SourceChangeCheck check = sourceChangeCheckRepository.save(SourceChangeCheck.start(SourceChangeCheckKind.EPSS, null, now, now));
        int readCount = 0;
        int updatedCount = 0;
        try {
            for (int chunkStart = 0; chunkStart < cveIds.size(); chunkStart += EpssApiClient.MAXIMUM_CVES_PER_REQUEST) {
                List<String> chunk = cveIds.subList(chunkStart,
                        Math.min(chunkStart + EpssApiClient.MAXIMUM_CVES_PER_REQUEST, cveIds.size()));
                List<EpssScore> scores = epssApiClient.fetchScores(chunk);
                readCount += scores.size();
                updatedCount += epssScoreRecorder.record(scores);
            }
            check.finishSuccess(toCounts(readCount, updatedCount), clock.instant());
            log.info("[source change] epss refreshed : targets={}, read={}, updated={}", cveIds.size(), readCount, updatedCount);
        } catch (RuntimeException exception) {
            ErrorCode errorCode = exception instanceof CustomException customException
                    ? customException.getErrorCode()
                    : ErrorCode.EXTERNAL_API_ERROR;
            check.finishFailed(toCounts(readCount, updatedCount), errorCode.name(), clock.instant());
            log.warn("[source change] failed {} : kind=EPSS, code={}, read={}", errorCode.getStatus().value(),
                    errorCode.name(), readCount);
        }
        return Optional.of(sourceChangeCheckRepository.save(check));
    }

    // EPSS 는 읽은 수·갱신한 기사 수만 (나머지 건수는 NVD 추적용)
    private static SourceChangeCheckCounts toCounts(int readCount, int updatedCount) {
        return new SourceChangeCheckCounts(readCount, updatedCount, 0, 0, 0, 0);
    }
}
