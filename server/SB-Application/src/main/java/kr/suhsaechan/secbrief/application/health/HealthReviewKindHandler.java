package kr.suhsaechan.secbrief.application.health;

import java.util.List;
import kr.suhsaechan.secbrief.common.audit.AdminAuditAction;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import kr.suhsaechan.secbrief.common.review.ReviewAction;
import kr.suhsaechan.secbrief.common.review.ReviewActionInput;
import kr.suhsaechan.secbrief.common.review.ReviewActionResult;
import kr.suhsaechan.secbrief.common.review.ReviewButtonTone;
import kr.suhsaechan.secbrief.common.review.ReviewItem;
import kr.suhsaechan.secbrief.common.review.ReviewKindHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 운영 이상 감지 처리기 (#167, review_kind OPERATION_HEALTH): 확인(알림 멈춤, 회복 때 회복 알림) · 무시(1일, 공통)
 * 감지·회복은 HealthIncidentLifecycle (판정과 분리), 회복하면 대기 대상은 시스템이 처리 (recover)
 */
@Component
@RequiredArgsConstructor
public class HealthReviewKindHandler implements ReviewKindHandler {

    public static final String KIND_CODE = "OPERATION_HEALTH";
    public static final String ACKNOWLEDGE_ACTION = "acknowledge";

    private final HealthMonitorRegistry healthMonitorRegistry;

    @Override
    public String getKindCode() {
        return KIND_CODE;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(ACKNOWLEDGE_ACTION, null, List.of(), "확인", ReviewButtonTone.PRIMARY, "이 이상을 확인할까요?", "확인",
                        "「{name}」 알림을 멈추고 회복할 때까지 지켜봐요. 회복하면 한 번 더 알려 드려요.", "확인함",
                        AdminAuditAction.HEALTH_ALERT_ACKNOWLEDGE),
                ReviewAction.ignore("이 이상을 무시할까요?", "「{name}」을 {ignoreDays}일 동안 알림·확인할 일에서 빼요. 그 뒤에도 이상이면 다시 올라와요.",
                        "「{name}」을 무시했어요", AdminAuditAction.REVIEW_ITEM_IGNORE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        if (!ACKNOWLEDGE_ACTION.equals(action.code())) {
            throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        }
        return new ReviewActionResult(null, "「" + item.getDisplayName() + "」을 확인했어요. 회복하면 알려 드려요",
                "monitor=" + item.getOrigin());
    }

    /** 나온 곳 = 감시 항목 code > 이름 */
    @Override
    public String toOriginLabel(String origin) {
        return origin == null ? null : healthMonitorRegistry.labelOf(origin);
    }

    @Override
    public String toIgnoreDetail(ReviewItem item) {
        return "kind=" + KIND_CODE + ", monitor=" + item.getOrigin();
    }
}
