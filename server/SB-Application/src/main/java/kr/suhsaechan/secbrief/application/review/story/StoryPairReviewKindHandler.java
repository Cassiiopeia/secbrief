package kr.suhsaechan.secbrief.application.review.story;

import java.time.Clock;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.story.ArticleStory;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryWriter;
import kr.suhsaechan.secbrief.advisory.story.StoryJoinSource;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchLevel;
import kr.suhsaechan.secbrief.advisory.story.StoryMatchReason;
import kr.suhsaechan.secbrief.advisory.story.StoryPairKey;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 같은 사건 후보 처리기 (#163, review_kind STORY_PAIR): 묶기(두 기사를 한 묶음, 이미 묶음이 있으면 거기에) · 무시(영구, 묶기 틱이 다시 묶지 않음)
 * 무시는 공통 처리, 묶기 틱은 무시한 쌍을 review_item 에서 읽어 막음
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StoryPairReviewKindHandler implements ReviewKindHandler {

    public static final String JOIN_ACTION = "join";
    // 관리자가 묶은 쌍 점수 (match_score 열, CVE 일치와 같은 1.000)
    private static final double ADMIN_MATCH_SCORE = 1.0;
    // 결과 대상 표기 접두사 (처리한 표: 묶음 #12)
    private static final String STORY_TARGET_PREFIX = "#";

    private final ArticleStoryWriter articleStoryWriter;
    private final Clock clock;

    @Override
    public String getKindCode() {
        return StoryPairKey.REVIEW_KIND_CODE;
    }

    @Override
    public List<ReviewAction> getActions() {
        return List.of(
                ReviewAction.of(JOIN_ACTION, null, List.of(), "같은 사건으로 묶기", ReviewButtonTone.PRIMARY,
                        "두 기사를 묶을까요?", "묶기", "「{name}」 기사와 짝 기사를 한 묶음으로 보여요. 이미 묶음이 있으면 그 묶음에 넣어요.",
                        "묶음", AdminAuditAction.STORY_PAIR_JOIN),
                ReviewAction.ignore("다른 사건으로 둘까요?", "「{name}」 기사와 짝 기사는 다시 묶지도, 후보로 올리지도 않아요.",
                        "두 기사를 다른 사건으로 뒀어요", AdminAuditAction.REVIEW_ITEM_IGNORE));
    }

    @Override
    public ReviewActionResult handle(ReviewItem item, ReviewAction action, ReviewActionInput input) {
        if (!JOIN_ACTION.equals(action.code())) {
            throw new CustomException(ErrorCode.REVIEW_ACTION_NOT_FOUND);
        }
        StoryPairKey pairKey = StoryPairKey.parse(item.getTargetKey())
                .orElseThrow(() -> new CustomException(ErrorCode.REVIEW_ITEM_NOT_FOUND));
        ArticleStory story = articleStoryWriter.join(pairKey.articleIdLow(), pairKey.articleIdHigh(),
                new StoryMatch(StoryMatchLevel.AUTO, StoryMatchReason.ADMIN, ADMIN_MATCH_SCORE), StoryJoinSource.ADMIN, clock.instant());
        log.info("[review story pair] joined : itemId={}, story={}", item.getId(), story.getId());
        return new ReviewActionResult(STORY_TARGET_PREFIX + story.getId(),
                "두 기사를 묶음 #" + story.getId() + " 에 묶었어요 (기사 " + story.getArticleCount() + "건)",
                "story=" + story.getId() + ", articles=" + pairKey.toTargetKey());
    }

    @Override
    public String toOriginLabel(String origin) {
        return StoryPairReviewOrigin.toLabel(origin).orElse(null);
    }

    @Override
    public String toIgnoreDetail(ReviewItem item) {
        return "kind=" + StoryPairKey.REVIEW_KIND_CODE + ", articles=" + item.getTargetKey();
    }
}
