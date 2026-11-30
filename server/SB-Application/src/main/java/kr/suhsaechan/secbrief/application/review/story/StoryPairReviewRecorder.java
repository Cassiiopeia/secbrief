package kr.suhsaechan.secbrief.application.review.story;

import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.story.StoryMatch;
import kr.suhsaechan.secbrief.advisory.story.StoryPairKey;
import kr.suhsaechan.secbrief.common.review.ReviewEvidence;
import kr.suhsaechan.secbrief.common.review.ReviewItemRecorder;
import kr.suhsaechan.secbrief.common.review.ReviewSignal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 같은 사건 후보 1쌍 기록 (공통 검토 큐 STORY_PAIR): 대상 키 {작은 id}:{큰 id}, 표기 = 새 기사 제목(번역 우선), 근거 = 두 기사
 * 이미 처리·무시한 쌍은 공통 기록기가 상태 그대로 둠 (근거만 더함)
 */
@Component
@RequiredArgsConstructor
public class StoryPairReviewRecorder {

    private final ReviewItemRecorder reviewItemRecorder;
    private final ArticleRepository articleRepository;

    /** 호출부 트랜잭션 안 (묶기 틱), 반환은 대상 id */
    public long record(long subjectArticleId, long targetArticleId, StoryMatch match) {
        StoryPairKey pairKey = StoryPairKey.of(subjectArticleId, targetArticleId);
        String displayName = articleRepository.findById(subjectArticleId).map(StoryPairReviewRecorder::toDisplayTitle)
                .orElse("기사 " + subjectArticleId);
        String origin = StoryPairReviewOrigin.toOrigin(match);
        long itemId = 0;
        for (long articleId : new long[]{subjectArticleId, targetArticleId}) {
            itemId = reviewItemRecorder.record(new ReviewSignal(StoryPairKey.REVIEW_KIND_CODE, pairKey.toTargetKey(), displayName,
                    origin, ReviewEvidence.ofArticle(articleId)));
        }
        return itemId;
    }

    private static String toDisplayTitle(Article article) {
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        return translatedTitle == null || translatedTitle.isBlank() ? article.getTitle() : translatedTitle;
    }
}
