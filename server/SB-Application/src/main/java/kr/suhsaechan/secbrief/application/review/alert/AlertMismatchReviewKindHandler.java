package kr.suhsaechan.secbrief.application.review.alert;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationInput;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTagService;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewAction;
import kr.suhsaechan.secbrief.common.review.ReviewActionField;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewActionResult;
import kr.suhsaechan.secbrief.common.review.ReviewButtonTone;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.query.ReviewItemRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 알림 관심 기술 오탐 처리기 (#165, review_kind ALERT_MISMATCH): 별칭 빼기(연결 규칙 고치기) · 기사에서 태그 빼기 · 무시
 * 대상 = 관심 기술 1개 <-> 기사 1건 (AlertMismatchTarget), 별칭 원본 = 분류 카탈로그 match_terms
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertMismatchReviewKindHandler implements ReviewKindHandler {

    public static final String KIND_CODE = "ALERT_MISMATCH";
    public static final String REMOVE_ALIAS_ACTION = "remove-alias";
    public static final String REMOVE_ARTICLE_TAG_ACTION = "remove-article-tag";
    // 처리 폼 칸 이름: 뺄 별칭
    static final String ALIAS_FIELD = "alias";

    private final AdminCatalogTagService adminCatalogTagService;
    private final TagCatalogProvider tagCatalogProvider;
    private final ArticleRepository articleRepository;
    private final ReviewItemRepository reviewItemRepository;

    @Override
    public String getKindCode() {
        return KIND_CODE;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(REMOVE_ALIAS_ACTION, "연결 규칙 고치기",
                        List.of(ReviewActionField.text(ALIAS_FIELD, "뺄 별칭 (분류 낱말 그대로)", true, 100, "예: tomcat")),
                        "별칭 빼기", ReviewButtonTone.PRIMARY, "이 별칭을 뺄까요?", "별칭 빼기",
                        "「{name}」 연결을 만든 별칭을 분류 낱말에서 빼고 이 기사를 다시 분류해요. 같은 별칭으로 묶인 다른 기사는 '기사 전체 다시 분류' 때 바뀌어요.",
                        "별칭 빼기", AdminAuditAction.ALERT_MISMATCH_ALIAS_REMOVE),
                ReviewAction.of(REMOVE_ARTICLE_TAG_ACTION, null, List.of(),
                        "기사에서 태그 빼기", ReviewButtonTone.OUTLINE, "이 기사에서만 태그를 뺄까요?", "태그 빼기",
                        "「{name}」 기사에서 이 관심 기술 태그만 빼요. 분류 규칙은 그대로라 기사를 다시 분류하면 돌아올 수 있어요.",
                        "태그 빼기", AdminAuditAction.ALERT_MISMATCH_ARTICLE_TAG_REMOVE),
                ReviewAction.ignore("이 연결을 무시할까요?",
                        "「{name}」 연결에 관련 없어요가 {ignoreDays}일 동안 다시 와도 대기로 올리지 않아요.",
                        "「{name}」 연결을 무시했어요", AdminAuditAction.REVIEW_ITEM_IGNORE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        AlertMismatchTarget target = toTarget(item.getTargetKey());
        CatalogTagKind catalogKind = CatalogTagKind.valueOf(target.kind().name());
        Article article = articleRepository.findById(target.articleId())
                .orElseThrow(() -> new CustomException(ErrorCode.ALERT_MISMATCH_ARTICLE_NOT_FOUND));
        String resolvedTarget = catalogKind.name() + ":" + target.code();
        return switch (action.code()) {
            case REMOVE_ALIAS_ACTION -> removeAlias(target, catalogKind, input.find(ALIAS_FIELD), resolvedTarget);
            case REMOVE_ARTICLE_TAG_ACTION -> removeArticleTag(catalogKind, article, resolvedTarget);
            default -> throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        };
    }

    /** 뺄 별칭 기본값: 이 기사 분류 글에 든 그 항목의 가장 긴 낱말 (분류가 고른 낱말, 없으면 빈칸) */
    @Override
    public Map<String, String> toDefaultValues(ReviewItemRow item) {
        return reviewItemRepository.findById(item.id())
                .map(reviewItem -> AlertMismatchTarget.fromTargetKey(reviewItem.getTargetKey()))
                .flatMap(this::findLongestMatchedAlias)
                .map(alias -> Map.of(ALIAS_FIELD, alias))
                .orElse(Map.of());
    }

    @Override
    public String toOriginLabel(String origin) {
        try {
            return AdminDisplayLabels.ofCatalogTagKind(CatalogTagKind.valueOf(origin));
        } catch (IllegalArgumentException | NullPointerException exception) {
            return null;
        }
    }

    @Override
    public String toIgnoreDetail(ReviewItem item) {
        return "kind=" + KIND_CODE + ", target=" + item.getTargetKey();
    }

    // 별칭 빼기 > 이 기사 다시 분류 대기 > 커밋 뒤 카탈로그 다시 읽기
    private ReviewActionResult removeAlias(AlertMismatchTarget target, CatalogTagKind catalogKind, String alias,
                                           String resolvedTarget) {
        adminCatalogTagService.removeMatchTerm(catalogKind, target.code(), alias);
        articleRepository.requestReclassification(List.of(target.articleId()));
        tagCatalogProvider.invalidateAfterCommit();
        log.info("[review alert mismatch] alias removed : target={}, articleId={}", resolvedTarget, target.articleId());
        return new ReviewActionResult(resolvedTarget, "「" + alias + "」 별칭을 뺐어요. 이 기사는 곧 다시 분류돼요.",
                "target=" + resolvedTarget + ", alias=" + alias + ", articleId=" + target.articleId());
    }

    // 기사에서 그 태그만 빼기 (분야는 other 로)
    private ReviewActionResult removeArticleTag(CatalogTagKind catalogKind, Article article,
                                                String resolvedTarget) {
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        article.removeClassificationCode(catalogKind, catalog.toOtherCodeOrNull(CatalogTagKind.FIELD));
        log.info("[review alert mismatch] article tag removed : target={}, articleId={}", resolvedTarget, article.getId());
        return new ReviewActionResult(resolvedTarget, "기사에서 태그를 뺐어요. 이 기사로는 그 관심 기술 알림이 가지 않아요.",
                "target=" + resolvedTarget + ", articleId=" + article.getId());
    }

    // 그 항목 낱말 중 기사 분류 글(CPE·KEV·패키지·제목 속 이름·제목)에 든 것
    private Optional<String> findLongestMatchedAlias(AlertMismatchTarget target) {
        if (target == null) {
            return Optional.empty();
        }
        Optional<CatalogEntry> catalogEntry = tagCatalogProvider.getCatalog()
                .find(CatalogTagKind.valueOf(target.kind().name()), target.code());
        Optional<Article> article = articleRepository.findById(target.articleId());
        if (catalogEntry.isEmpty() || article.isEmpty()) {
            return Optional.empty();
        }
        return ArticleClassificationInput.from(article.get()).lowerCaseTexts().stream()
                .flatMap(text -> catalogEntry.get().termMatcher().findMatchedTerms(text).stream())
                .max(Comparator.comparingInt(String::length));
    }

    private static AlertMismatchTarget toTarget(String targetKey) {
        AlertMismatchTarget target = AlertMismatchTarget.fromTargetKey(targetKey);
        if (target == null) {
            throw new CustomException(ErrorCode.ALERT_MISMATCH_ARTICLE_NOT_FOUND);
        }
        return target;
    }

}
