package kr.suhsaechan.secbrief.advisory.story;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryRow;
import kr.suhsaechan.secbrief.advisory.dto.StoryArticleResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 같은 사건 묶음 조회 (앱 API, #163): 기사 여러 건의 묶음 요약 (목록), 기사 1건의 같은 사건 보도 (상세)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleStoryQueryService {

    // 상세에 싣는 같은 사건 보도 최대 수 (묶음 최대 30건 중)
    public static final int MAXIMUM_STORY_ARTICLE_COUNT = 20;

    private final ArticleStoryRepository articleStoryRepository;
    private final ArticleStoryMemberRepository articleStoryMemberRepository;
    private final ArticleRepository articleRepository;

    /** 기사 id > 묶음 요약 (묶인 기사만 들어 있음) */
    public Map<Long, ArticleStorySummaryResponse> findSummaries(Collection<Long> articleIds) {
        if (articleIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, ArticleStorySummaryResponse> summaryByArticleId = new HashMap<>();
        for (ArticleStorySummaryRow summaryRow : articleStoryMemberRepository.findSummaryRows(articleIds)) {
            summaryByArticleId.put(summaryRow.articleId(),
                    new ArticleStorySummaryResponse(summaryRow.storyId(), summaryRow.articleCount()));
        }
        return summaryByArticleId;
    }

    /** 묶음 요약 1건 (묶음 없으면 빈 값) */
    public Optional<ArticleStorySummaryResponse> findSummary(long articleId) {
        return Optional.ofNullable(findSummaries(List.of(articleId)).get(articleId));
    }

    /** 같은 사건 보도: 대표 먼저 > 최신순, 자기 자신 제외, 최대 20건 (묶음 없으면 빈 목록) */
    public List<StoryArticleResponse> findStoryArticles(long articleId) {
        Optional<ArticleStoryMember> member = articleStoryMemberRepository.findById(articleId);
        if (member.isEmpty()) {
            return List.of();
        }
        Optional<ArticleStory> story = articleStoryRepository.findById(member.get().getStoryId());
        if (story.isEmpty()) {
            return List.of();
        }
        long leadArticleId = story.get().getLeadArticleId();
        Map<Long, StoryMatchReason> reasonByArticleId = articleStoryMemberRepository.findAllByStoryId(story.get().getId()).stream()
                .filter(storyMember -> storyMember.getArticleId() != articleId)
                .collect(Collectors.toMap(ArticleStoryMember::getArticleId, ArticleStoryMember::getMatchReason));
        ArticleStorySummaryResponse storySummary = new ArticleStorySummaryResponse(story.get().getId(), story.get().getArticleCount());
        return articleRepository.findAllById(reasonByArticleId.keySet()).stream()
                .sorted(Comparator.comparing((Article storyArticle) -> storyArticle.getId() != leadArticleId)
                        .thenComparing(Article::getPublishedAt, Comparator.reverseOrder())
                        .thenComparing(Article::getId, Comparator.reverseOrder()))
                .limit(MAXIMUM_STORY_ARTICLE_COUNT)
                .map(storyArticle -> new StoryArticleResponse(ArticleResponse.from(storyArticle).withStory(storySummary),
                        storyArticle.getId() == leadArticleId, reasonByArticleId.get(storyArticle.getId())))
                .toList();
    }
}
