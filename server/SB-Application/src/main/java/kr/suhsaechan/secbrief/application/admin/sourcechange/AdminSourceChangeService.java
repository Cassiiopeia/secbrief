package kr.suhsaechan.secbrief.application.admin.sourcechange;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKindCount;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeRepository;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheck;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckKind;
import kr.suhsaechan.secbrief.advisory.change.SourceChangeCheckRepository;
import kr.suhsaechan.secbrief.advisory.constant.CollectStatus;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 원문 변경 관리자 화면 조회 (#153): 숫자 > 확인할 일 > 종류별 7일 건수 > 실행 기록 20건 > 최근 변경 50건
 * 대시보드 확인할 일·AI 브리핑 화면도 같은 판정(isNvdTrackingStale·대기 수)을 씀
 */
@Service
@Transactional(readOnly = true)
public class AdminSourceChangeService {

    // 숫자·종류별 건수를 세는 기간
    public static final Duration RECENT_DURATION = Duration.ofDays(7);
    // NVD 추적 성공이 이보다 오래되면 확인할 일 (틱 2시간 x 3번)
    public static final Duration NVD_TRACKING_STALE_DURATION = Duration.ofHours(6);
    // 끝나지 않은 기록을 중단됨으로 보는 시간 (한 번 실행은 몇 분이면 끝남)
    public static final Duration CHECK_INTERRUPTED_DURATION = Duration.ofHours(1);
    private static final int CHECK_ROW_COUNT = 20;
    private static final int CHANGE_ROW_COUNT = 50;
    private static final List<SourceChangeCheckKind> NVD_CHECK_KINDS =
            List.of(SourceChangeCheckKind.NVD_BACKFILL, SourceChangeCheckKind.NVD_MODIFIED);

    private final ArticleChangeRepository articleChangeRepository;
    private final SourceChangeCheckRepository sourceChangeCheckRepository;
    private final ArticleRepository articleRepository;
    private final SystemConfigService systemConfigService;
    private final Clock clock;
    // 추적 틱이 꺼져 있으면 오래 성공 없음 신호를 내지 않음
    private final boolean isTrackingEnabled;

    public AdminSourceChangeService(ArticleChangeRepository articleChangeRepository,
                                    SourceChangeCheckRepository sourceChangeCheckRepository,
                                    ArticleRepository articleRepository, SystemConfigService systemConfigService,
                                    Clock clock, @Value("${secbrief.source-change.enabled}") boolean isTrackingEnabled) {
        this.articleChangeRepository = articleChangeRepository;
        this.sourceChangeCheckRepository = sourceChangeCheckRepository;
        this.articleRepository = articleRepository;
        this.systemConfigService = systemConfigService;
        this.clock = clock;
        this.isTrackingEnabled = isTrackingEnabled;
    }

    public AdminSourceChangeOverview loadOverview() {
        Instant now = clock.instant();
        Instant recentSince = now.minus(RECENT_DURATION);
        List<AdminSourceChangeKindRow> kindRows = toKindRows(articleChangeRepository.countByKindSince(recentSince));
        Optional<SourceChangeCheck> lastNvdSuccess = findLastNvdSuccess();
        return new AdminSourceChangeOverview(
                articleChangeRepository.countChangedArticlesSince(recentSince),
                articleRepository.countSummaryRefreshPending(),
                kindRows.stream().filter(row -> row.kind() == ArticleChangeKind.BRIEF_REWRITTEN)
                        .mapToLong(AdminSourceChangeKindRow::visibleCount).sum(),
                systemConfigService.getInt(ConfigKey.SUMMARY_REFRESH_DAILY_LIMIT),
                articleRepository.countWithdrawn(),
                lastNvdSuccess.map(SourceChangeCheck::getFinishedAt).orElse(null),
                articleRepository.findLatestEpssScoredOn(),
                findLastNvdFailureErrorCode(),
                isNvdTrackingStale(lastNvdSuccess, now),
                kindRows,
                sourceChangeCheckRepository.findAllByOrderByStartedAtDesc(Limit.of(CHECK_ROW_COUNT)).stream()
                        .map(check -> AdminSourceChangeCheckRow.from(check, isInterrupted(check, now))).toList(),
                toChangeRows(articleChangeRepository.findByIsBackfillFalseOrderByDetectedAtDescIdAsc(Limit.of(CHANGE_ROW_COUNT))));
    }

    /** 대시보드 확인할 일: NVD 추적이 마지막에 실패했거나 6시간 넘게 성공이 없는지 (추적이 꺼져 있으면 false) */
    public boolean isNvdTrackingFailing() {
        return findLastNvdFailureErrorCode() != null || isNvdTrackingStale(findLastNvdSuccess(), clock.instant());
    }

    /** AI 브리핑 화면: 원문이 바뀌어 다시 쓰기를 기다리는 기사 수 */
    public long countRefreshPending() {
        return articleRepository.countSummaryRefreshPending();
    }

    private Optional<SourceChangeCheck> findLastNvdSuccess() {
        return sourceChangeCheckRepository.findTopByCheckKindInAndStatusOrderByWindowEndDesc(NVD_CHECK_KINDS,
                CollectStatus.SUCCESS);
    }

    /** 마지막 NVD 시도가 실패면 그 에러 코드 (그 뒤 성공했으면 null, 이상 감지 요약에도 씀 #167) */
    public String findLastNvdFailureErrorCode() {
        return sourceChangeCheckRepository.findTopByCheckKindInOrderByStartedAtDesc(NVD_CHECK_KINDS)
                .filter(check -> check.getStatus() == CollectStatus.FAILED)
                .map(SourceChangeCheck::getErrorCode)
                .orElse(null);
    }

    // 추적이 켜져 있는데 성공이 6시간 넘게 없음 (한 번도 없으면, 기사가 없을 수도 있어 첫 시도 이후부터만)
    private boolean isNvdTrackingStale(Optional<SourceChangeCheck> lastNvdSuccess, Instant now) {
        if (!isTrackingEnabled) {
            return false;
        }
        if (lastNvdSuccess.isPresent()) {
            return lastNvdSuccess.get().getFinishedAt().isBefore(now.minus(NVD_TRACKING_STALE_DURATION));
        }
        return sourceChangeCheckRepository.findTopByCheckKindInOrderByStartedAtDesc(NVD_CHECK_KINDS)
                .map(check -> check.getStartedAt().isBefore(now.minus(NVD_TRACKING_STALE_DURATION)))
                .orElse(false);
    }

    private static boolean isInterrupted(SourceChangeCheck check, Instant now) {
        return check.getStatus() == null && check.getStartedAt().isBefore(now.minus(CHECK_INTERRUPTED_DURATION));
    }

    // 종류 9개 모두 (없는 종류는 0건, 화면 순서 = 종류 순서)
    private static List<AdminSourceChangeKindRow> toKindRows(List<ArticleChangeKindCount> kindCounts) {
        return Arrays.stream(ArticleChangeKind.values())
                .map(kind -> new AdminSourceChangeKindRow(kind, kind.label(),
                        sumCount(kindCounts, kind, false), sumCount(kindCounts, kind, true)))
                .toList();
    }

    private static long sumCount(List<ArticleChangeKindCount> kindCounts, ArticleChangeKind kind, boolean isBackfill) {
        return kindCounts.stream()
                .filter(kindCount -> kindCount.changeKind() == kind && kindCount.isBackfill() == isBackfill)
                .mapToLong(ArticleChangeKindCount::changeCount).sum();
    }

    // 기사 제목 묶음 조회 1번 (번역 제목 > 원문 제목)
    private List<AdminSourceChangeRow> toChangeRows(List<ArticleChange> changes) {
        Map<Long, Article> articleById = articleRepository.findAllById(
                        changes.stream().map(ArticleChange::getArticleId).distinct().toList()).stream()
                .collect(Collectors.toMap(Article::getId, Function.identity()));
        return changes.stream().map(change -> new AdminSourceChangeRow(change.getArticleId(),
                        Optional.ofNullable(articleById.get(change.getArticleId())).map(AdminSourceChangeService::toShownTitle).orElse(null),
                        change.getChangeKind().label(), change.getPreviousValue(), change.getCurrentValue(),
                        change.getDetectedAt()))
                .toList();
    }

    private static String toShownTitle(Article article) {
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        return translatedTitle != null ? translatedTitle : article.getTitle();
    }
}
