package kr.suhsaechan.secbrief.advisory.service;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.dto.ArticlePageResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSearchCondition;
import kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryQueryService;
import org.springframework.data.jpa.domain.Specification;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기사 목록: 필터 + 커서 페이지 (한 건 더 읽어 다음 커서 판정, 건수 쿼리 없음), AI 상태와 무관하게 모두
 * 같은 사건 묶음 (#163): 접기를 켜면 묶음마다 조건에 맞는 가장 최근 1건만, 항목마다 묶음 요약
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleQueryService {

    private final ArticleRepository articleRepository;
    private final ArticleStoryQueryService articleStoryQueryService;

    public ArticlePageResponse findArticles(ArticleSearchCondition condition) {
        return findArticles(condition, false);
    }

    public ArticlePageResponse findArticles(ArticleSearchCondition condition, boolean isStoryCollapsed) {
        int pageSize = condition.toPageSize();
        ArticleCursor cursor = condition.cursor() == null || condition.cursor().isBlank()
                ? null
                : ArticleCursor.decode(condition.cursor());

        Specification<Article> searchSpecification = ArticleSpecifications.toSearchSpecification(condition, cursor);
        if (isStoryCollapsed) {
            searchSpecification = searchSpecification.and(
                    ArticleSpecifications.isStoryRepresentative(ArticleSpecifications.toSearchSpecification(condition, null)));
        }
        List<Article> articles = articleRepository.findBy(
                searchSpecification,
                query -> query.sortBy(ArticleSpecifications.NEWEST_FIRST).limit(pageSize + 1).all());

        // pageSize 보다 많이 읽혔으면 다음 페이지 있음
        boolean hasNextPage = articles.size() > pageSize;
        List<Article> pageArticles = hasNextPage ? articles.subList(0, pageSize) : articles;
        String nextCursor = null;
        if (hasNextPage) {
            Article lastArticle = pageArticles.get(pageArticles.size() - 1);
            nextCursor = ArticleCursor.encode(lastArticle.getPublishedAt(), lastArticle.getId());
        }
        Map<Long, ArticleStorySummaryResponse> storySummaryByArticleId =
                articleStoryQueryService.findSummaries(pageArticles.stream().map(Article::getId).toList());
        return new ArticlePageResponse(pageArticles.stream()
                .map(article -> ArticleResponse.from(article).withStory(storySummaryByArticleId.get(article.getId())))
                .toList(), nextCursor);
    }
}
