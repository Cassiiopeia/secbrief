package kr.suhsaechan.secbrief.application.health.source;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.paper.PaperCollectService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 켜진 출처 전체의 판정 재료 읽기: 조회 6번 > 출처마다 기준선 계산 > 묶음
 * 출처 감시 5종은 판정 1회 공용 보관(HealthCheckTickCache, 키 TICK_CACHE_KEY)으로 같은 묶음을 씀
 */
@Component
@RequiredArgsConstructor
public class SourceHealthSnapshotLoader {

    // 수집 집계 기간 (기준 실패율·0개 이력), 최근 창 (폭증·중복)
    public static final Duration STATISTICS_PERIOD = Duration.ofDays(14);
    public static final Duration RECENT_WINDOW = Duration.ofHours(6);
    public static final String TICK_CACHE_KEY = "source-health-snapshots";

    private final SourceRepository sourceRepository;
    private final SourceHealthQueryRepository sourceHealthQueryRepository;
    private final PaperCollectService paperCollectService;

    @Transactional(readOnly = true)
    public List<SourceHealthSnapshot> loadEnabledSources(Instant now) {
        List<Source> sources = sourceRepository.findAllByIsEnabledTrueOrderByIdAsc();
        Map<Long, List<PublishedHourCount>> hourCountsBySourceId = sourceHealthQueryRepository.findPublishedHourCounts(now);
        Map<Long, SourceArticleRange> articleRangeBySourceId = sourceHealthQueryRepository.findArticleRanges();
        Map<Long, List<SourceCollectRunSample>> recentRunsBySourceId = sourceHealthQueryRepository.findRecentRuns(now);
        Map<Long, SourceRunStatistics> statisticsBySourceId = sourceHealthQueryRepository.findRunStatistics(now);
        Map<Long, Instant> lastActivityBySourceId = sourceHealthQueryRepository.findLastActivityTimes(now);
        Map<Long, SourceRecentTitleCount> titleCountBySourceId = sourceHealthQueryRepository.findRecentTitleCounts(now);
        return sources.stream().map(source -> {
            SourceArticleRange articleRange = articleRangeBySourceId.get(source.getId());
            SourceRecentTitleCount titleCount = titleCountBySourceId.getOrDefault(source.getId(), SourceRecentTitleCount.EMPTY);
            return new SourceHealthSnapshot(source.getCode(), source.getDisplayName(), source.getIntervalMinutes(),
                    articleRange == null ? null : articleRange.firstCollectedAt(),
                    laterOf(lastActivityBySourceId.get(source.getId()), articleRange == null ? null : articleRange.lastCollectedAt()),
                    SourceCollectBaseline.calculate(hourCountsBySourceId.getOrDefault(source.getId(), List.of()),
                            articleRange == null ? null : articleRange.firstPublishedAt(), now),
                    recentRunsBySourceId.getOrDefault(source.getId(), List.of()),
                    statisticsBySourceId.getOrDefault(source.getId(), SourceRunStatistics.EMPTY),
                    titleCount.collectedCount(), titleCount.duplicateTitleCount(),
                    paperCollectService.findMissingSetting(source).orElse(null));
        }).toList();
    }

    /** 출처 1곳 기준선 (출처 상태 화면) */
    @Transactional(readOnly = true)
    public SourceCollectBaseline loadBaseline(long sourceId, Instant now) {
        SourceArticleRange articleRange = sourceHealthQueryRepository.findArticleRanges().get(sourceId);
        return SourceCollectBaseline.calculate(sourceHealthQueryRepository.findPublishedHourCounts(now)
                .getOrDefault(sourceId, List.of()), articleRange == null ? null : articleRange.firstPublishedAt(), now);
    }

    private static Instant laterOf(Instant left, Instant right) {
        if (left == null) {
            return right;
        }
        return right == null || left.isAfter(right) ? left : right;
    }
}
