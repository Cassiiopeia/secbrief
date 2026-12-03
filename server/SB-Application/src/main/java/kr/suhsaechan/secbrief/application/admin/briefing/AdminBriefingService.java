package kr.suhsaechan.secbrief.application.admin.briefing;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchMethod;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchResult;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchTarget;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetcher;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.admin.briefing.quality.AdminBriefingQualityService;
import kr.suhsaechan.secbrief.advisory.summary.ArticleSummaryUsageBoard;
import kr.suhsaechan.secbrief.application.ai.AiBudgetGuard;
import kr.suhsaechan.secbrief.application.summary.ArticleSummaryResultRecorder;
import kr.suhsaechan.secbrief.common.config.ConfigKey;
import kr.suhsaechan.secbrief.common.config.SystemConfigService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 브리핑 관리 (#129): 화면 숫자 묶음, 기사 1건 미리보기(+ 품질 점검 결과 #164), 기사별 다시 요약, 브리핑 숨기기·다시 보이기
 * 다시 요약은 요약 입력만 다시 받아 대기로 바꿈 > AI 호출은 요약 틱이 하루 예산·하루 호출 상한 안에서 함 (화면 요청에서 부르지 않음)
 */
@Slf4j
@Service
public class AdminBriefingService {

    // 최근 실패 표 건수
    static final int RECENT_FAILURE_LIMIT = 20;
    // 고쳐 쓰기 비율 기간 (7일), 대응 모아보기 연결률 기간 (30일)
    private static final Duration CALL_STATS_DURATION = Duration.ofDays(7);
    private static final Duration RESPONSE_GUIDE_DURATION = Duration.ofDays(30);

    private final AdminBriefingQueryRepository adminBriefingQueryRepository;
    private final ArticleRepository articleRepository;
    private final SourceTextRefetcher sourceTextRefetcher;
    private final ArticleSummaryResultRecorder articleSummaryResultRecorder;
    private final SystemConfigService systemConfigService;
    private final AiBudgetGuard aiBudgetGuard;
    private final ArticleSummaryUsageBoard articleSummaryUsageBoard;
    private final AdminBriefingQualityService adminBriefingQualityService;
    private final Clock clock;
    // 운영 설정 summary-refetch.* (화면에는 보여 주기만)
    private final boolean isRefetchJobEnabled;
    private final int refetchBatchSize;
    private final int refetchDailyArticleLimit;
    private final long refetchTickMilliseconds;

    public AdminBriefingService(AdminBriefingQueryRepository adminBriefingQueryRepository,
                                ArticleRepository articleRepository, SourceTextRefetcher sourceTextRefetcher,
                                ArticleSummaryResultRecorder articleSummaryResultRecorder,
                                SystemConfigService systemConfigService, AiBudgetGuard aiBudgetGuard,
                                ArticleSummaryUsageBoard articleSummaryUsageBoard,
                                AdminBriefingQualityService adminBriefingQualityService, Clock clock,
                                @Value("${secbrief.summary-refetch.enabled}") boolean isRefetchJobEnabled,
                                @Value("${secbrief.summary-refetch.batch-size}") int refetchBatchSize,
                                @Value("${secbrief.summary-refetch.daily-article-limit}") int refetchDailyArticleLimit,
                                @Value("${secbrief.summary-refetch.tick-milliseconds}") long refetchTickMilliseconds) {
        this.adminBriefingQueryRepository = adminBriefingQueryRepository;
        this.articleRepository = articleRepository;
        this.sourceTextRefetcher = sourceTextRefetcher;
        this.articleSummaryResultRecorder = articleSummaryResultRecorder;
        this.systemConfigService = systemConfigService;
        this.aiBudgetGuard = aiBudgetGuard;
        this.articleSummaryUsageBoard = articleSummaryUsageBoard;
        this.adminBriefingQualityService = adminBriefingQualityService;
        this.clock = clock;
        this.isRefetchJobEnabled = isRefetchJobEnabled;
        this.refetchBatchSize = refetchBatchSize;
        this.refetchDailyArticleLimit = refetchDailyArticleLimit;
        this.refetchTickMilliseconds = refetchTickMilliseconds;
    }

    public AdminBriefingOverview loadOverview() {
        Instant now = clock.instant();
        return new AdminBriefingOverview(
                adminBriefingQueryRepository.countByStatus(),
                adminBriefingQueryRepository.countSummaryCalls(now.minus(CALL_STATS_DURATION)),
                adminBriefingQueryRepository.measureResponseGuideCoverage(now.minus(RESPONSE_GUIDE_DURATION)),
                loadSettings(),
                adminBriefingQueryRepository.countByStatusPerSource(),
                adminBriefingQueryRepository.findRecentFailures(RECENT_FAILURE_LIMIT));
    }

    /**
     * 미리보기용 기사 1건 (없으면 RESOURCE_NOT_FOUND)
     */
    @Transactional(readOnly = true)
    public AdminBriefingPreview findPreview(long articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        return AdminBriefingPreview.of(article, adminBriefingQualityService.findQuality(articleId,
                article.getSummaryState().getQualityCheckedAt() != null));
    }

    /**
     * 브리핑 숨기기·다시 보이기 (#164): 저장된 브리핑이 있는 기사만 (없으면 ARTICLE_BRIEF_NOT_FOUND), 반환은 바뀌었는지
     */
    @Transactional
    public boolean changeBriefVisibility(long articleId, boolean isVisible) {
        Article article = articleRepository.findByIdForUpdate(articleId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!article.getSummaryState().hasStoredBrief()) {
            throw new CustomException(ErrorCode.ARTICLE_BRIEF_NOT_FOUND);
        }
        if (article.getSummaryState().isBriefHidden() != isVisible) {
            return false;
        }
        if (isVisible) {
            article.getSummaryState().showBrief();
        } else {
            article.getSummaryState().hideBrief(clock.instant());
        }
        return true;
    }

    /**
     * 다시 요약: 기사 확인 > 대상 확인(실패·입력 없음) > 다시 받는 출처인지 > 요약 입력 다시 받기 > 대기로 (행 잠금)
     * 반환: 기사 제목 (화면 안내용)
     */
    public String requestResummary(long articleId) {
        SourceTextRefetchTarget refetchTarget = findResummaryTarget(articleId);
        if (SourceTextRefetchMethod.of(refetchTarget.sourceCode()) == SourceTextRefetchMethod.NOT_SUPPORTED) {
            throw new CustomException(ErrorCode.ARTICLE_SOURCE_TEXT_REFETCH_NOT_SUPPORTED);
        }
        // 원문 요청은 트랜잭션 밖 (수 초 걸릴 수 있음)
        SourceTextRefetchResult refetchResult = sourceTextRefetcher.refetch(refetchTarget);
        if (!refetchResult.isRecovered()) {
            log.warn("[admin briefing] rejected 502 : source text not recovered, articleId={}, status={}, reason={}",
                    articleId, refetchResult.status(), refetchResult.failureReason());
            throw new CustomException(ErrorCode.ARTICLE_SOURCE_TEXT_NOT_RECOVERED);
        }
        if (!articleSummaryResultRecorder.requeueWithSourceText(articleId, refetchResult.sourceText())) {
            throw new CustomException(ErrorCode.ARTICLE_RESUMMARY_NOT_ALLOWED);
        }
        return refetchTarget.title();
    }

    // 다시 요약 대상 기사 > 다시 받기 입력 (출처 코드, 제목, 원문 주소, CVE)
    private SourceTextRefetchTarget findResummaryTarget(long articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!article.canResummarize()) {
            throw new CustomException(ErrorCode.ARTICLE_RESUMMARY_NOT_ALLOWED);
        }
        return new SourceTextRefetchTarget(article.getSource().getCode(), article.getTitle(), article.getOriginalUrl(),
                article.getCveId());
    }

    // 이번 달 예산 상태·오늘 요약 사용량(마지막 틱 기준)도 함께 (#252)
    private AdminSummarySettings loadSettings() {
        return new AdminSummarySettings(systemConfigService.getInt(ConfigKey.SUMMARY_BATCH_SIZE),
                systemConfigService.getInt(ConfigKey.SUMMARY_DAILY_LIMIT), aiBudgetGuard.isBudgetExhausted(),
                isRefetchJobEnabled, refetchBatchSize, refetchDailyArticleLimit,
                Duration.ofMillis(refetchTickMilliseconds).toMinutes(),
                articleSummaryUsageBoard.currentDailyUsage(), aiBudgetGuard.findMonthlyBudgetStatus());
    }
}
