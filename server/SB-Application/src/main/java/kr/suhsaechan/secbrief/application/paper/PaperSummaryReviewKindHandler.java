package kr.suhsaechan.secbrief.application.paper;

import java.time.Clock;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.Paper;
import kr.suhsaechan.secbrief.advisory.paper.PaperRepository;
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
import org.springframework.stereotype.Component;

/**
 * 논문 요약 실패 처리기 (#193, review_kind PAPER_SUMMARY): 다시 요약 · 제목·링크만 공개 · 숨기기
 * 다시 요약은 초록이 남아 있을 때만 (요약 실패 논문은 검토가 끝날 때까지 초록을 둠)
 */
@Component
@RequiredArgsConstructor
public class PaperSummaryReviewKindHandler implements ReviewKindHandler {

    public static final String RETRY_ACTION = "retry";
    public static final String TITLE_ONLY_ACTION = "title-only";
    public static final String HIDE_ACTION = "hide";
    // 자세히 볼 화면: 관리자 논문 상세 /admin/papers/{논문 id}
    private static final String PAPER_DETAIL_PATH_PREFIX = "/admin/papers/";

    private final PaperRepository paperRepository;
    private final Clock clock;

    @Override
    public String getKindCode() {
        return PaperSummaryReviewTarget.KIND_CODE;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(RETRY_ACTION, null, List.of(), "다시 요약", ReviewButtonTone.PRIMARY,
                        "논문을 다시 요약할까요?", "다시 요약",
                        "「{name}」 초록을 요약 대기에 다시 넣어요. 시도 횟수는 0부터 다시 세요.",
                        "다시 요약", AdminAuditAction.PAPER_SUMMARY_RETRY),
                ReviewAction.of(TITLE_ONLY_ACTION, null, List.of(), "제목·링크만 공개", ReviewButtonTone.OUTLINE,
                        "요약 없이 둘까요?", "제목·링크만",
                        "「{name}」은 앱에서 원문 제목과 공식 출판처 링크만 보여 줘요. 보관하지 않는 출처의 초록은 지워요.",
                        "제목·링크만", AdminAuditAction.PAPER_SUMMARY_TITLE_ONLY),
                ReviewAction.of(HIDE_ACTION, null, List.of(), "숨기기", ReviewButtonTone.GHOST,
                        "논문을 숨길까요?", "숨기기",
                        "「{name}」을 앱 목록·트렌드·알림에서 빼요. 논문 화면에서 다시 보이게 할 수 있어요.",
                        "숨김", AdminAuditAction.PAPER_HIDE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        long paperId = PaperSummaryReviewTarget.findPaperId(item.getTargetKey())
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ITEM_NOT_FOUND));
        Paper paper = paperRepository.findByIdForUpdate(paperId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        return switch (action.code()) {
            case RETRY_ACTION -> {
                if (!paper.requestResummary()) {
                    throw new CustomException(ErrorCode.PAPER_ABSTRACT_NOT_AVAILABLE);
                }
                yield new ReviewActionResult(null, "「" + item.getDisplayName() + "」 요약 대기에 넣었어요", "paperId=" + paperId + ", retry");
            }
            case TITLE_ONLY_ACTION -> {
                paper.settleWithoutSummary();
                yield new ReviewActionResult(null, "「" + item.getDisplayName() + "」은 제목·링크만 보여 줘요",
                        "paperId=" + paperId + ", titleOnly");
            }
            case HIDE_ACTION -> {
                paper.hide(clock.instant());
                paper.settleWithoutSummary();
                yield new ReviewActionResult(null, "「" + item.getDisplayName() + "」을 숨겼어요", "paperId=" + paperId + ", hidden");
            }
            default -> throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        };
    }

    @Override
    public String toOriginLabel(String origin) {
        return PaperSummaryReviewTarget.toOriginLabel(origin);
    }

    @Override
    public String toDetailPath(ReviewItemRow item) {
        return PaperSummaryReviewTarget.findPaperId(item.targetKey()).map(paperId -> PAPER_DETAIL_PATH_PREFIX + paperId)
                .orElse(null);
    }
}
