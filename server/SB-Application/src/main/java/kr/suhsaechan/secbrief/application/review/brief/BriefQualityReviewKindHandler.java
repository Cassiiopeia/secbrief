package kr.suhsaechan.secbrief.application.review.brief;

import java.time.Clock;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchMethod;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchResult;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetchTarget;
import kr.suhsaechan.secbrief.advisory.refetch.SourceTextRefetcher;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.summary.quality.BriefQualityCheckTrigger;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewAction;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewActionResult;
import kr.suhsaechan.secbrief.common.review.ReviewButtonTone;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.query.ReviewItemRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 의심 브리핑 처리기 (#164, review_kind BRIEF_QUALITY): 문제 없음 · 다시 쓰기 · 숨기고 원문 링크만
 * 다시 쓰기·숨기기는 지금 브리핑이 검토 대상 브리핑과 같을 때만 (그 사이 바뀌었으면 ARTICLE_BRIEF_CHANGED)
 * 다시 쓴 브리핑은 저장 직후 다시 점검 > 여전히 의심이면 새 검토 대상
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BriefQualityReviewKindHandler implements ReviewKindHandler {

    public static final String NO_PROBLEM_ACTION = "no-problem";
    public static final String REWRITE_ACTION = "rewrite";
    public static final String HIDE_ACTION = "hide";
    // 자세히 볼 화면: 브리핑 미리보기 /admin/briefings/{기사 id}
    private static final String BRIEFING_PREVIEW_PATH_PREFIX = "/admin/briefings/";

    private final ArticleRepository articleRepository;
    private final SourceTextRefetcher sourceTextRefetcher;
    private final Clock clock;

    @Override
    public String getKindCode() {
        return BriefQualityReviewTarget.KIND_CODE;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(REWRITE_ACTION, null, List.of(), "다시 쓰기", ReviewButtonTone.PRIMARY,
                        "브리핑을 다시 쓸까요?", "다시 쓰기",
                        "「{name}」 원문 글을 다시 받아 요약 대기에 넣어요. 지금 브리핑은 지우고, 새 브리핑은 저장할 때 다시 점검해요.",
                        "다시 쓰기", AdminAuditAction.BRIEF_QUALITY_REWRITE),
                ReviewAction.of(HIDE_ACTION, null, List.of(), "숨기고 원문 링크만", ReviewButtonTone.OUTLINE,
                        "브리핑을 숨길까요?", "숨기기",
                        "「{name}」 브리핑을 앱에서 숨겨요. 앱은 제목·사실 값·원문 링크만 보여 줘요. 미리보기에서 다시 보이게 할 수 있어요.",
                        "숨김", AdminAuditAction.BRIEF_QUALITY_HIDE),
                ReviewAction.of(NO_PROBLEM_ACTION, null, List.of(), "문제 없음", ReviewButtonTone.GHOST,
                        "문제 없다고 표시할까요?", "문제 없음",
                        "「{name}」 브리핑을 그대로 둬요. 같은 브리핑은 다시 올리지 않아요.",
                        "문제 없음", AdminAuditAction.BRIEF_QUALITY_APPROVE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        long articleId = BriefQualityReviewTarget.findArticleId(item.getTargetKey())
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ITEM_NOT_FOUND));
        return switch (action.code()) {
            case NO_PROBLEM_ACTION -> new ReviewActionResult(null, "「" + item.getDisplayName() + "」 브리핑을 그대로 뒀어요",
                    "articleId=" + articleId);
            case REWRITE_ACTION -> rewrite(item, articleId);
            case HIDE_ACTION -> hide(item, articleId);
            default -> throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        };
    }

    @Override
    public String toOriginLabel(String origin) {
        return BriefQualityCheckTrigger.toLabel(origin);
    }

    @Override
    public String toDetailPath(ReviewItemRow item) {
        return BriefQualityReviewTarget.findArticleId(item.targetKey()).map(articleId -> BRIEFING_PREVIEW_PATH_PREFIX + articleId)
                .orElse(null);
    }

    // 다시 쓰기: 같은 브리핑 확인 > 다시 받는 출처인지 > 원문 글 다시 받기 > 대기로 (AI 호출은 다음 요약 틱)
    private ReviewActionResult rewrite(ReviewItem item, long articleId) {
        Article article = findSameBriefArticle(item, articleId);
        String sourceCode = article.getSource().getCode();
        if (SourceTextRefetchMethod.of(sourceCode) == SourceTextRefetchMethod.NOT_SUPPORTED) {
            throw new CustomException(ErrorCode.ARTICLE_SOURCE_TEXT_REFETCH_NOT_SUPPORTED);
        }
        SourceTextRefetchResult refetchResult = sourceTextRefetcher.refetch(new SourceTextRefetchTarget(sourceCode,
                article.getTitle(), article.getOriginalUrl(), article.getCveId()));
        if (!refetchResult.isRecovered()) {
            log.warn("[review brief quality] rejected 502 : source text not recovered, articleId={}, status={}", articleId,
                    refetchResult.status());
            throw new CustomException(ErrorCode.ARTICLE_SOURCE_TEXT_NOT_RECOVERED);
        }
        if (!article.requestQualityRewrite(refetchResult.sourceText())) {
            throw new CustomException(ErrorCode.ARTICLE_BRIEF_NOT_FOUND);
        }
        return new ReviewActionResult(null, "「" + item.getDisplayName() + "」 요약 대기에 넣었어요. 다음 요약 작업(3분마다)에서 다시 써요",
                "articleId=" + articleId + ", requeued");
    }

    private ReviewActionResult hide(ReviewItem item, long articleId) {
        Article article = findSameBriefArticle(item, articleId);
        article.getSummaryState().hideBrief(clock.instant());
        return new ReviewActionResult(null, "「" + item.getDisplayName() + "」 브리핑을 숨겼어요. 앱은 원문 링크만 보여 줘요",
                "articleId=" + articleId + ", hidden");
    }

    // 기사 잠금 > 브리핑이 검토 대상과 같은지 (없으면 ARTICLE_BRIEF_NOT_FOUND, 바뀌었으면 ARTICLE_BRIEF_CHANGED)
    private Article findSameBriefArticle(ReviewItem item, long articleId) {
        Article article = articleRepository.findByIdForUpdate(articleId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        if (!article.getSummaryState().hasStoredBrief()) {
            throw new CustomException(ErrorCode.ARTICLE_BRIEF_NOT_FOUND);
        }
        if (!BriefQualityReviewTarget.isSameBrief(item.getTargetKey(), articleId, article.getSummaryState().getBrief())) {
            throw new CustomException(ErrorCode.ARTICLE_BRIEF_CHANGED);
        }
        return article;
    }
}
