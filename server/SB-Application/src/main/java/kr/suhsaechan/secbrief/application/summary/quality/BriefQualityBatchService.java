package kr.suhsaechan.secbrief.application.summary.quality;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.SeoulCalendar;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchMethod;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchResult;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchTarget;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetcher;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

/**
 * 저장한 브리핑 일괄 품질 점검 (관리자 버튼, AI 호출 없음): 오늘 남은 상한 확인 > 점검 안 한 브리핑(최신부터) > 건별 원문 글 다시 받기 > 점검·기록
 * 원문 글을 다시 받는 데 1건 2~6초라 가상 스레드 1개에서 돌림 (요청은 바로 반환), 한 번에 1회차만
 * 원문 글을 받지 못한 출처(KEV·GitHub 권고·The Hacker News 등)·일부만 받는 출처(데일리시큐·보안 전문 매체, 게시자 요약)·실패 건은 제목·사실 값만 대조 (FACTS_ONLY)
 */
@Slf4j
@Service
public class BriefQualityBatchService {

    // 수집 때 요약 입력보다 짧은 글만 다시 받는 곳: 게시자 요약 (데일리시큐는 피드 요약문보다 짧아 날짜·숫자 오탐 25건 중 22건 #164 실측, 보안 전문 매체 12곳 #192)
    private static final Set<SourceTextRefetchMethod> PARTIAL_REFETCH_METHODS = Set.of(SourceTextRefetchMethod.ARTICLE_PAGE_DESCRIPTION);

    private final ArticleRepository articleRepository;
    private final SourceTextRefetcher sourceTextRefetcher;
    private final BriefQualityCheckService briefQualityCheckService;
    private final BriefQualityCheckRepository briefQualityCheckRepository;
    private final SystemConfigService systemConfigService;
    private final Clock clock;
    private final ExecutorService batchExecutor =
            Executors.newSingleThreadExecutor(Thread.ofVirtual().name("brief-quality-batch-", 0).factory());
    private final AtomicBoolean isBatchRunning = new AtomicBoolean(false);
    // 마지막(또는 지금) 회차 진행 (화면 표시용, 서버를 다시 띄우면 없음)
    private volatile BriefQualityBatchProgress lastProgress;

    public BriefQualityBatchService(ArticleRepository articleRepository, SourceTextRefetcher sourceTextRefetcher,
                                    BriefQualityCheckService briefQualityCheckService,
                                    BriefQualityCheckRepository briefQualityCheckRepository,
                                    SystemConfigService systemConfigService, Clock clock) {
        this.articleRepository = articleRepository;
        this.sourceTextRefetcher = sourceTextRefetcher;
        this.briefQualityCheckService = briefQualityCheckService;
        this.briefQualityCheckRepository = briefQualityCheckRepository;
        this.systemConfigService = systemConfigService;
        this.clock = clock;
    }

    /**
     * 회차 시작 (돌고 있으면 그대로): 반환은 이번 회차 대상 수 (0: 돌고 있음·상한 다 씀·대상 없음, 이유는 화면이 진행·남은 수로 보여 줌)
     */
    public int startIfIdle() {
        int remainingCount = countRemainingToday();
        if (remainingCount <= 0 || !isBatchRunning.compareAndSet(false, true)) {
            return 0;
        }
        // 출처를 함께 읽은 기사 (다시 받기 입력: 출처 코드·제목·원문 주소·CVE)
        List<Article> targets;
        try {
            targets = articleRepository.findBriefQualityCheckTargets(Limit.of(remainingCount));
        } catch (RuntimeException exception) {
            isBatchRunning.set(false);
            throw exception;
        }
        if (targets.isEmpty()) {
            isBatchRunning.set(false);
            return 0;
        }
        BriefQualityBatchProgress progress = BriefQualityBatchProgress.started(clock.instant(), targets.size());
        lastProgress = progress;
        batchExecutor.execute(() -> {
            try {
                checkAll(targets, progress);
            } finally {
                progress.finish(clock.instant());
                isBatchRunning.set(false);
                log.info("[brief quality] batch finished : checked={}, suspicious={}, factsOnly={}", progress.getCheckedCount(),
                        progress.getSuspiciousCount(), progress.getFactsOnlyCount());
            }
        });
        return targets.size();
    }

    /** 회차 1번을 이 스레드에서 끝까지 (테스트·startIfIdle 공통) */
    void checkAll(List<Article> targets, BriefQualityBatchProgress progress) {
        for (Article article : targets) {
            try {
                // 원문 글 다시 받기(트랜잭션 밖) > 점검·기록
                String sourceText = refetchSourceText(article);
                briefQualityCheckService.checkAndRecord(article.getId(), sourceText, BriefQualityCheckTrigger.BATCH)
                        .ifPresent(progress::add);
            } catch (RuntimeException exception) {
                // 그 건만 건너뜀 (점검 표시가 비어 다음 회차에 다시)
                log.warn("[brief quality] batch item failed : articleId={}, cause={}", article.getId(),
                        exception.getClass().getSimpleName());
            }
        }
    }

    // 다시 받는 출처만 (실패·내용 없음·일부만 받는 곳은 null > 사실 값만 대조)
    private String refetchSourceText(Article article) {
        String sourceCode = article.getSource().getCode();
        SourceTextRefetchMethod method = SourceTextRefetchMethod.of(sourceCode);
        if (method == SourceTextRefetchMethod.NOT_SUPPORTED || PARTIAL_REFETCH_METHODS.contains(method)) {
            return null;
        }
        SourceTextRefetchResult refetchResult = sourceTextRefetcher.refetch(new SourceTextRefetchTarget(sourceCode,
                article.getTitle(), article.getOriginalUrl(), article.getCveId()));
        return refetchResult.isRecovered() ? refetchResult.sourceText() : null;
    }

    /** 오늘(서울 날짜) 남은 일괄 점검 수 = 하루 상한 - 오늘 일괄 점검 기록 수 */
    public int countRemainingToday() {
        Instant now = clock.instant();
        int dailyLimit = systemConfigService.getInt(ConfigKey.BRIEF_QUALITY_DAILY_CHECK_LIMIT);
        return Math.max(0, dailyLimit - briefQualityCheckRepository.countSince(BriefQualityCheckTrigger.BATCH,
                SeoulCalendar.startOfToday(now)));
    }

    public boolean isRunning() {
        return isBatchRunning.get();
    }

    /** 마지막 회차 진행 (없으면 빈 값) */
    public Optional<BriefQualityBatchProgress> findLastProgress() {
        return Optional.ofNullable(lastProgress);
    }
}
