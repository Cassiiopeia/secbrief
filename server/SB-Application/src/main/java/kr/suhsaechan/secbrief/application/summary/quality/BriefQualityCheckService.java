package kr.suhsaechan.secbrief.application.summary.quality;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefQualityPolicy;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefQualityReport;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefQualitySource;
import kr.suhsaechan.secbrief.advisory.summary.quality.BriefSuspicion;
import kr.suhsaechan.secbrief.application.review.brief.BriefQualityReviewTarget;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 브리핑 품질 점검 1건 (AI 호출 없음): 기사 잠금 > 저장된 브리핑 대조(BriefQualityPolicy) > 의심이면 공통 검토 큐 근거 > 점검 표시 > 점검 기록
 * 의심 1개 = 근거 1개 (같은 브리핑의 같은 의심은 한 번만), 브리핑이 바뀌면 새 검토 대상 (BriefQualityReviewTarget)
 */
@Slf4j
@Service
public class BriefQualityCheckService {

    private final ArticleRepository articleRepository;
    private final ReviewItemRecorder reviewItemRecorder;
    private final BriefQualityCheckRepository briefQualityCheckRepository;
    // 늘 새 트랜잭션 (요약 기록 커밋 뒤 afterCommit 에서도 불림)
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    public BriefQualityCheckService(ArticleRepository articleRepository, ReviewItemRecorder reviewItemRecorder,
                                    BriefQualityCheckRepository briefQualityCheckRepository,
                                    PlatformTransactionManager transactionManager, Clock clock) {
        this.articleRepository = articleRepository;
        this.reviewItemRecorder = reviewItemRecorder;
        this.briefQualityCheckRepository = briefQualityCheckRepository;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.transactionTemplate.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.clock = clock;
    }

    /**
     * 새 브리핑 저장 직후 (요약 틱·다시 요약 작업): 저장할 때 쓴 원문 글로 점검
     * 실패는 로그만 (요약 결과는 그대로, 점검 표시가 비어 일괄 점검이 다시 봄)
     */
    public void checkSavedBrief(long articleId, String summarizedSourceText) {
        try {
            checkAndRecord(articleId, summarizedSourceText, BriefQualityCheckTrigger.SAVE);
        } catch (RuntimeException exception) {
            log.warn("[brief quality] check failed : articleId={}, cause={}", articleId, exception.getClass().getSimpleName());
        }
    }

    /**
     * 점검 1건 (자기 트랜잭션): 브리핑이 없으면(그 사이 지워짐) 빈 값
     * sourceText: 원문 글 (못 받았으면 null > 사실 값만 대조)
     */
    public Optional<BriefQualityReport> checkAndRecord(long articleId, String sourceText, BriefQualityCheckTrigger trigger) {
        return transactionTemplate.execute(status -> {
            Article article = articleRepository.findByIdForUpdate(articleId).orElse(null);
            if (article == null || !article.getSummaryState().hasStoredBrief()) {
                return Optional.<BriefQualityReport>empty();
            }
            ArticleBrief brief = article.getSummaryState().getBrief();
            BriefQualityReport report = BriefQualityPolicy.inspect(brief, toQualitySource(article, sourceText));
            Instant checkedAt = clock.instant();
            Long reviewItemId = report.isSuspicious() ? recordSuspicions(article, brief, report, trigger) : null;
            article.getSummaryState().markQualityChecked(checkedAt);
            briefQualityCheckRepository.insert(articleId, article.getSource().getCode(), trigger, report, reviewItemId, checkedAt);
            if (report.isSuspicious()) {
                log.info("[brief quality] suspicious : articleId={}, trigger={}, scope={}, kinds={}", articleId, trigger,
                        report.scope(), report.toKindCodes());
            }
            return Optional.of(report);
        });
    }

    // 의심마다 근거 1개 (예시 글 = 의심 값·근거), 표기는 번역 제목 > 원문 제목
    private long recordSuspicions(Article article, ArticleBrief brief, BriefQualityReport report, BriefQualityCheckTrigger trigger) {
        String targetKey = BriefQualityReviewTarget.toTargetKey(article.getId(), brief);
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        String displayName = translatedTitle == null || translatedTitle.isBlank() ? article.getTitle() : translatedTitle;
        long reviewItemId = 0;
        for (BriefSuspicion suspicion : report.suspicions()) {
            reviewItemId = reviewItemRecorder.record(new ReviewSignal(BriefQualityReviewTarget.KIND_CODE, targetKey, displayName,
                    trigger.name(), new ReviewEvidence(suspicion.toEvidenceKey(), null, suspicion.toSampleText(), 1, false)));
        }
        return reviewItemId;
    }

    private static BriefQualitySource toQualitySource(Article article, String sourceText) {
        return new BriefQualitySource(article.getTitle(), article.getAiAnalysisState().getTranslatedTitle(), sourceText,
                article.getSourceFacts(), article.getCveId(), article.getCvssScore());
    }
}
