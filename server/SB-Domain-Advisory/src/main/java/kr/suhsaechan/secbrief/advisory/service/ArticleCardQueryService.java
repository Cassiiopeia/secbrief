package kr.suhsaechan.secbrief.advisory.service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.dto.ArticleStorySummaryResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 번호로 기사 카드 묶음 (저장한 소식, #127): 목록과 같은 카드 모양, 요청 순서 그대로, 없는·철회된 기사는 빠짐
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleCardQueryService {

    private final ArticleRepository articleRepository;
    private final ArticleStoryQueryService articleStoryQueryService;

    /** 번호 목록 > 카드 (중복 번호는 처음 1번만) */
    public List<ArticleResponse> findCardsInRequestOrder(Collection<Long> articleIds) {
        List<Long> distinctArticleIds = List.copyOf(new LinkedHashSet<>(articleIds));
        if (distinctArticleIds.isEmpty()) {
            return List.of();
        }
        Map<Long, Article> articleById = articleRepository.findAllById(distinctArticleIds).stream()
                .filter(article -> !article.getSourceChangeState().isWithdrawn())
                .collect(Collectors.toMap(Article::getId, Function.identity()));
        Map<Long, ArticleStorySummaryResponse> storySummaryByArticleId =
                articleStoryQueryService.findSummaries(articleById.keySet());
        return distinctArticleIds.stream()
                .map(articleById::get)
                .filter(Objects::nonNull)
                .map(article -> ArticleResponse.from(article).withStory(storySummaryByArticleId.get(article.getId())))
                .toList();
    }

    public boolean existsArticle(long articleId) {
        return articleRepository.existsById(articleId);
    }
}
