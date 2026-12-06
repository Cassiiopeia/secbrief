package kr.suhsaechan.secbrief.application.glossary;

import java.util.List;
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
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class GlossaryDefinitionReviewHandler implements ReviewKindHandler {
    private static final String PUBLISH = "publish";
    private static final String REJECT = "reject";
    private static final String SOURCE_CHECK = "sourceChecked";
    private static final String CONFIRMED = "confirmed";
    private final SecurityGlossaryService glossary;

    @Override
    public String getKindCode() {
        return SecurityGlossaryService.REVIEW_KIND;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(PUBLISH, "풀이 공개", List.of(ReviewActionField.select(SOURCE_CHECK, "원문과 풀이 확인", true,
                                List.of(new ReviewFieldOption(CONFIRMED, "원문과 전체 풀이를 확인했어요")), "확인해 주세요")),
                        "공개", ReviewButtonTone.PRIMARY, "이 풀이를 공개할까요?", "공개",
                        "앱에서 「{name}」의 이 풀이를 보여 줘요.", "공개", AdminAuditAction.GLOSSARY_DEFINITION_PUBLISH),
                ReviewAction.of(REJECT, null, List.of(), "반려", ReviewButtonTone.OUTLINE,
                        "이 풀이를 반려할까요?", "반려", "「{name}」의 현재 공개 풀이는 그대로 보여요.",
                        "반려", AdminAuditAction.GLOSSARY_DEFINITION_REJECT));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        String id = item.getTargetKey();
        return switch (action.code()) {
            case PUBLISH -> {
                if (!CONFIRMED.equals(input.find(SOURCE_CHECK))) {
                    throw new CustomException(ErrorCode.INVALID_REQUEST);
                }
                glossary.publish(Long.parseLong(id));
                yield new ReviewActionResult(id, "「" + item.getDisplayName() + "」 풀이를 공개했어요.", "definitionId=" + id);
            }
            case REJECT -> new ReviewActionResult(id, "풀이를 반려했어요.", "definitionId=" + id);
            default -> throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        };
    }

    @Override
    public String toDetailPath(ReviewItemRow item) {
        return SecurityGlossaryService.ADMIN_PATH + "?definitionId=" + item.targetKey();
    }

    @Override
    public String toOriginLabel(String origin) {
        return "AI_DRAFT".equals(origin) ? "AI 초안" : "직접 입력한 초안";
    }
}
