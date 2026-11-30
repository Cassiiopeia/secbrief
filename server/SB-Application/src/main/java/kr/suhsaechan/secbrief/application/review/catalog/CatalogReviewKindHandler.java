package kr.suhsaechan.secbrief.application.review.catalog;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTagContent;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTopicContent;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalRecorder;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogProposalSource;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTagService;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTopicService;
import kr.suhsaechan.secbrief.application.admin.classification.AdminClassificationService;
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
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandler;
import kr.suhsaechan.secbrief.common.review.query.ReviewItemRow;
import lombok.extern.slf4j.Slf4j;

/**
 * 분류 후보 처리기 (#144 동작 그대로, 종류 1개당 빈 1개: 주제·기술 분야·제품): 승인·합치기·무시
 * 승인·합치기 > 근거 기사 재분류 (주제는 일반인 기사만 바로, 분야·제품은 분류 틱 대기, AI 호출 없음)
 */
@Slf4j
public class CatalogReviewKindHandler implements ReviewKindHandler {

    public static final String APPROVE_ACTION = "approve";
    public static final String MERGE_ACTION = "merge";
    // 승인으로 만든 항목의 순서 (기존 시드 사이 뒤쪽, 그 밖(999) 앞)
    static final int APPROVED_DISPLAY_ORDER = 500;
    // 처리 폼 칸 이름 (관리자 폼 값 키)
    static final String CODE_FIELD = "code";
    static final String NAME_FIELD = "name";
    static final String SHORT_NAME_FIELD = "shortName";
    static final String AI_DESCRIPTION_FIELD = "aiDescription";
    static final String FIELD_CODE_FIELD = "fieldCode";
    static final String GROUP_CODE_FIELD = "groupCode";
    static final String TARGET_CODE_FIELD = "targetCode";

    private final CatalogTagKind catalogKind;
    private final ReviewItemRepository reviewItemRepository;
    private final ArticleRepository articleRepository;
    private final AdminCatalogTagService adminCatalogTagService;
    private final AdminCatalogTopicService adminCatalogTopicService;

    public CatalogReviewKindHandler(CatalogTagKind catalogKind, ReviewItemRepository reviewItemRepository,
                                    ArticleRepository articleRepository, AdminCatalogTagService adminCatalogTagService,
                                    AdminCatalogTopicService adminCatalogTopicService) {
        this.catalogKind = catalogKind;
        this.reviewItemRepository = reviewItemRepository;
        this.articleRepository = articleRepository;
        this.adminCatalogTagService = adminCatalogTagService;
        this.adminCatalogTopicService = adminCatalogTopicService;
    }

    @Override
    public String getKindCode() {
        return CatalogProposalRecorder.toReviewKindCode(catalogKind);
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(APPROVE_ACTION, "새 항목으로 승인", toApprovalFields(), "승인", ReviewButtonTone.PRIMARY,
                        "새 항목으로 만들까요?", "승인",
                        "「{name}」 이름으로 새 항목을 만들고 근거 기사 {evidenceCount}건을 다시 분류해요. 코드는 나중에 바꿀 수 없어요.",
                        "승인", AdminAuditAction.CATALOG_PROPOSAL_APPROVE),
                ReviewAction.of(MERGE_ACTION, "기존 항목에 합치기",
                        List.of(ReviewActionField.select(TARGET_CODE_FIELD, "합칠 항목", true, toMergeTargetOptions(), "항목 고르기")
                                .withHiddenLabel()),
                        "합치기", ReviewButtonTone.OUTLINE, "기존 항목에 합칠까요?", "합치기",
                        "「{name}」 이름을 고른 항목의 별칭으로 더하고 근거 기사 {evidenceCount}건을 다시 분류해요.",
                        "합침", AdminAuditAction.CATALOG_PROPOSAL_MERGE),
                ReviewAction.ignore("후보를 무시할까요?", "「{name}」 이름이 다시 나와도 대기로 올리지 않아요.",
                        "「{name}」 후보를 무시했어요", AdminAuditAction.CATALOG_PROPOSAL_IGNORE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        return switch (action.code()) {
            case APPROVE_ACTION -> approve(item, input);
            case MERGE_ACTION -> merge(item, input.find(TARGET_CODE_FIELD));
            default -> throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        };
    }

    @Override
    public Map<String, String> toDefaultValues(ReviewItemRow item) {
        return Map.of(CODE_FIELD, AdminClassificationService.toSuggestedCode(catalogKind, item.displayName()),
                NAME_FIELD, item.displayName());
    }

    @Override
    public String toOriginLabel(String origin) {
        return CatalogProposalSource.AI.name().equals(origin) ? "AI 가 낸 이름" : "제목 속 이름";
    }

    @Override
    public String toIgnoreDetail(ReviewItem item) {
        return "kind=" + catalogKind.name();
    }

    /** 승인: 새 항목(후보 이름을 별칭으로) > 근거 기사 재분류 */
    private ReviewActionResult approve(ReviewItem item, ReviewActionInput input) {
        String requestedCode = input.find(CODE_FIELD);
        String name = input.find(NAME_FIELD);
        String createdCode = switch (catalogKind) {
            case TOPIC -> adminCatalogTopicService.create(requestedCode, new CatalogTopicContent(name,
                    input.find(SHORT_NAME_FIELD), input.find(AI_DESCRIPTION_FIELD), item.getDisplayName(),
                    APPROVED_DISPLAY_ORDER)).getCode();
            case FIELD, PRODUCT -> adminCatalogTagService.create(catalogKind, requestedCode, toTagContent(item, input)).getCode();
            default -> throw new CustomException(ErrorCode.CATALOG_PROPOSAL_TARGET_INVALID);
        };
        int reassignedCount = reassignArticles(item, createdCode);
        log.info("[admin classification] approved : kind={}, code={}, articles={}", catalogKind, createdCode, reassignedCount);
        return new ReviewActionResult(createdCode, "「" + name + "」 항목을 만들고 기사 " + reassignedCount + "건을 다시 분류해요",
                "code=" + requestedCode + ", articles=" + reassignedCount);
    }

    /** 합치기: 대상 항목 별칭에 후보 이름 > 근거 기사 재분류 */
    private ReviewActionResult merge(ReviewItem item, String targetCode) {
        String normalizedTargetCode = targetCode == null ? "" : targetCode.strip();
        switch (catalogKind) {
            case TOPIC -> adminCatalogTopicService.addMatchTerm(normalizedTargetCode, item.getDisplayName());
            case FIELD, PRODUCT -> adminCatalogTagService.addMatchTerm(catalogKind, normalizedTargetCode, item.getDisplayName());
            default -> throw new CustomException(ErrorCode.CATALOG_PROPOSAL_TARGET_INVALID);
        }
        int reassignedCount = reassignArticles(item, normalizedTargetCode);
        log.info("[admin classification] merged : kind={}, target={}, articles={}", catalogKind, normalizedTargetCode,
                reassignedCount);
        return new ReviewActionResult(normalizedTargetCode, "기존 항목에 합치고 기사 " + reassignedCount + "건을 다시 분류해요",
                "target=" + normalizedTargetCode + ", articles=" + reassignedCount);
    }

    // 근거 기사 재분류 (종류별), 반환은 바꾼·대기로 돌린 기사 수
    private int reassignArticles(ReviewItem item, String code) {
        List<Long> articleIds = reviewItemRepository.findEvidenceArticleIds(item.getId());
        if (articleIds.isEmpty()) {
            return 0;
        }
        return switch (catalogKind) {
            case TOPIC -> articleRepository.changeGeneralTopic(articleIds, code, ArticleTopicCode.GENERAL);
            case FIELD -> articleRepository.requestReclassificationWithAiField(articleIds, code);
            default -> articleRepository.requestReclassification(articleIds);
        };
    }

    // 승인 칸: code·이름·짧은 이름 + 주제는 AI 설명, 제품은 기술 분야·인기 묶음
    private List<ReviewActionField> toApprovalFields() {
        List<ReviewActionField> fields = new ArrayList<>(List.of(
                ReviewActionField.text(CODE_FIELD, catalogKind == CatalogTagKind.TOPIC ? "코드 (예: MALWARE)" : "코드 (예: web-app)",
                        true, 64, null),
                ReviewActionField.text(NAME_FIELD, "이름", true, 80, null),
                ReviewActionField.text(SHORT_NAME_FIELD, "짧은 이름", false, 40, "비우면 이름과 같아요")));
        if (catalogKind == CatalogTagKind.TOPIC) {
            fields.add(ReviewActionField.text(AI_DESCRIPTION_FIELD, "AI 설명 (영어 한 줄)", false, 300,
                    "예: malware families, RATs, infostealers"));
        }
        if (catalogKind == CatalogTagKind.PRODUCT) {
            fields.add(ReviewActionField.select(FIELD_CODE_FIELD, "기술 분야", false,
                    toOptions(CatalogTagKind.FIELD, false), "없음"));
            fields.add(ReviewActionField.select(GROUP_CODE_FIELD, "인기 묶음", false,
                    toOptions(CatalogTagKind.PRODUCT_GROUP, false), "검색으로만"));
        }
        return fields;
    }

    // 합치기 대상: 같은 종류 항목 전부 (숨긴 것 포함, 순서대로), "이름 (code)"
    private List<ReviewFieldOption> toMergeTargetOptions() {
        if (catalogKind == CatalogTagKind.TOPIC) {
            return adminCatalogTopicService.findAll().stream()
                    .map(topic -> new ReviewFieldOption(topic.getCode(), topic.getName() + " (" + topic.getCode() + ")")).toList();
        }
        return toOptions(catalogKind, true);
    }

    private List<ReviewFieldOption> toOptions(CatalogTagKind kind, boolean isCodeShown) {
        return adminCatalogTagService.findAllByKind(kind).stream()
                .map(tag -> new ReviewFieldOption(tag.getCode(),
                        isCodeShown ? tag.getName() + " (" + tag.getCode() + ")" : tag.getName()))
                .toList();
    }

    // 분야: 이름·낱말만, 제품: + 기술 분야·인기 묶음 (참조 검증은 AdminCatalogTagService)
    private CatalogTagContent toTagContent(ReviewItem item, ReviewActionInput input) {
        boolean isProduct = catalogKind == CatalogTagKind.PRODUCT;
        return new CatalogTagContent(input.find(NAME_FIELD), input.find(SHORT_NAME_FIELD),
                isProduct ? input.find(GROUP_CODE_FIELD) : null, isProduct ? input.find(FIELD_CODE_FIELD) : null,
                item.getDisplayName(), false, APPROVED_DISPLAY_ORDER);
    }
}
