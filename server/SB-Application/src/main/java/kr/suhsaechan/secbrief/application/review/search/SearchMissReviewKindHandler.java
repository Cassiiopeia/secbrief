package kr.suhsaechan.secbrief.application.review.search;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTag;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTagContent;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.search.ArticleSearchService;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTagService;
import kr.suhsaechan.secbrief.application.admin.classification.AdminClassificationService;
import kr.suhsaechan.secbrief.application.admin.label.AdminDisplayLabels;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewAction;
import kr.suhsaechan.secbrief.common.review.ReviewActionField;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewActionResult;
import kr.suhsaechan.secbrief.common.review.ReviewButtonTone;
import kr.suhsaechan.secbrief.common.review.ReviewFieldOption;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.query.ReviewItemRow;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 검색 실패 검색어 처리기 (#166, review_kind SEARCH_MISS): 별칭 추가(기존 제품·분야) · 카탈로그 제품 추가 · 무시
 * 별칭 원본 = 분류 카탈로그 match_terms (검색 넓히기와 분류가 같이 씀), 처리 뒤 같은 검색어 글자 일치 결과 수를 안내·기록
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SearchMissReviewKindHandler implements ReviewKindHandler {

    public static final String KIND_CODE = "SEARCH_MISS";
    public static final String ADD_ALIAS_ACTION = "add-alias";
    public static final String ADD_PRODUCT_ACTION = "add-product";
    // 처리 폼 칸 이름: 별칭 대상(종류:code), 새 제품 code·이름·분야·묶음
    static final String ALIAS_TARGET_FIELD = "aliasTarget";
    static final String CODE_FIELD = "code";
    static final String NAME_FIELD = "name";
    static final String FIELD_CODE_FIELD = "fieldCode";
    static final String GROUP_CODE_FIELD = "groupCode";
    // 별칭 대상 값: {종류}:{code} (예: PRODUCT:oracle-weblogic)
    private static final String ALIAS_TARGET_DELIMITER = ":";
    // 별칭을 더할 수 있는 종류 2개 (검색 넓히기 대상과 같음)
    private static final List<CatalogTagKind> ALIAS_TARGET_KINDS = List.of(CatalogTagKind.PRODUCT, CatalogTagKind.FIELD);
    // 검색어로 만든 제품의 순서 (분류 후보 승인과 같은 자리)
    private static final int ADDED_PRODUCT_DISPLAY_ORDER = 500;

    private final AdminCatalogTagService adminCatalogTagService;
    private final TagCatalogProvider tagCatalogProvider;
    private final ArticleSearchService articleSearchService;

    @Override
    public String getKindCode() {
        return KIND_CODE;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(ADD_ALIAS_ACTION, "기존 항목에 별칭 추가",
                        List.of(ReviewActionField.select(ALIAS_TARGET_FIELD, "별칭을 더할 항목", true, toAliasTargetOptions(),
                                "제품·기술 분야 고르기").withHiddenLabel()),
                        "별칭 추가", ReviewButtonTone.PRIMARY, "별칭으로 더할까요?", "별칭 추가",
                        "「{name}」 검색어를 고른 항목의 별칭으로 더해요. 기사 분류 낱말에도 함께 들어가요.",
                        "별칭 추가", AdminAuditAction.SEARCH_QUERY_ALIAS_ADD),
                ReviewAction.of(ADD_PRODUCT_ACTION, "새 제품으로 추가", List.of(
                                ReviewActionField.text(CODE_FIELD, "코드 (예: web-app)", true, 64, null),
                                ReviewActionField.text(NAME_FIELD, "이름", true, 80, null),
                                ReviewActionField.select(FIELD_CODE_FIELD, "기술 분야", false, toOptions(CatalogTagKind.FIELD), "없음"),
                                ReviewActionField.select(GROUP_CODE_FIELD, "인기 묶음", false, toOptions(CatalogTagKind.PRODUCT_GROUP),
                                        "검색으로만")),
                        "제품 추가", ReviewButtonTone.OUTLINE, "새 제품으로 만들까요?", "제품 추가",
                        "「{name}」 검색어를 첫 별칭으로 새 제품을 만들어요. 코드는 나중에 바꿀 수 없어요.",
                        "제품 추가", AdminAuditAction.SEARCH_QUERY_PRODUCT_ADD),
                ReviewAction.ignore("검색어를 무시할까요?", "「{name}」 검색어가 {ignoreDays}일 동안 다시 실패해도 대기로 올리지 않아요.",
                        "「{name}」 검색어를 무시했어요", AdminAuditAction.REVIEW_ITEM_IGNORE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        String resolvedTarget = switch (action.code()) {
            case ADD_ALIAS_ACTION -> addAlias(item, input.find(ALIAS_TARGET_FIELD));
            case ADD_PRODUCT_ACTION -> addProduct(item, input);
            default -> throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        };
        invalidateCatalogAfterCommit();
        long resultCount = articleSearchService.countKeywordMatches(item.getDisplayName());
        log.info("[review search miss] resolved : action={}, target={}, results={}", action.code(), resolvedTarget, resultCount);
        String resultMessage = resultCount > 0 ? "이제 이 검색어로 소식 " + resultCount + "건이 나와요"
                : "아직 이 검색어로 나오는 소식은 없어요. 새 소식부터 찾아요";
        return new ReviewActionResult(resolvedTarget, "「" + item.getDisplayName() + "」 검색어를 처리했어요. " + resultMessage,
                "target=" + resolvedTarget + ", results=" + resultCount);
    }

    @Override
    public Map<String, String> toDefaultValues(ReviewItemRow item) {
        return Map.of(CODE_FIELD, AdminClassificationService.toSuggestedCode(CatalogTagKind.PRODUCT, item.displayName()),
                NAME_FIELD, item.displayName());
    }

    @Override
    public String toIgnoreDetail(ReviewItem item) {
        return "kind=" + KIND_CODE;
    }

    // 별칭: 대상 값(종류:code) 확인 > 그 항목 분류 낱말에 검색어 더함
    private String addAlias(ReviewItem item, String aliasTarget) {
        String[] kindAndCode = aliasTarget == null ? new String[0] : aliasTarget.split(ALIAS_TARGET_DELIMITER, 2);
        CatalogTagKind kind = kindAndCode.length == 2 ? toAliasTargetKind(kindAndCode[0]) : null;
        if (kind == null) {
            throw new CustomException(ErrorCode.SEARCH_ALIAS_TARGET_INVALID);
        }
        CatalogTag catalogTag = adminCatalogTagService.addMatchTerm(kind, kindAndCode[1], item.getDisplayName());
        return kind.name() + ALIAS_TARGET_DELIMITER + catalogTag.getCode();
    }

    // 새 제품: 검색어가 첫 별칭 (이름·참조 검증은 AdminCatalogTagService)
    private String addProduct(ReviewItem item, ReviewActionInput input) {
        CatalogTag catalogTag = adminCatalogTagService.create(CatalogTagKind.PRODUCT, input.find(CODE_FIELD),
                new CatalogTagContent(input.find(NAME_FIELD), null, input.find(GROUP_CODE_FIELD), input.find(FIELD_CODE_FIELD),
                        item.getDisplayName(), false, ADDED_PRODUCT_DISPLAY_ORDER));
        return CatalogTagKind.PRODUCT.name() + ALIAS_TARGET_DELIMITER + catalogTag.getCode();
    }

    // 커밋 뒤 카탈로그 다시 읽게 (처리 중 다른 요청이 커밋 전 값을 캐시에 담아 30초 낡지 않게)
    private void invalidateCatalogAfterCommit() {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                tagCatalogProvider.invalidate();
            }
        });
    }

    // 별칭 대상 선택지: 제품 > 기술 분야 (숨긴 것 포함), "제품 · 이름 (code)"
    private List<ReviewFieldOption> toAliasTargetOptions() {
        return ALIAS_TARGET_KINDS.stream().flatMap(kind -> adminCatalogTagService.findAllByKind(kind).stream()
                        .map(tag -> new ReviewFieldOption(kind.name() + ALIAS_TARGET_DELIMITER + tag.getCode(),
                                AdminDisplayLabels.ofCatalogTagKind(kind) + " · " + tag.getName() + " (" + tag.getCode() + ")")))
                .toList();
    }

    private List<ReviewFieldOption> toOptions(CatalogTagKind kind) {
        return adminCatalogTagService.findAllByKind(kind).stream()
                .map(tag -> new ReviewFieldOption(tag.getCode(), tag.getName())).toList();
    }

    private static CatalogTagKind toAliasTargetKind(String kindName) {
        return ALIAS_TARGET_KINDS.stream().filter(kind -> kind.name().equals(kindName)).findFirst().orElse(null);
    }
}
