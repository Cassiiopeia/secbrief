package kr.suhsaechan.secbrief.advisory.service;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeRepository;
import kr.suhsaechan.secbrief.advisory.dto.ArticleDetailResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.policy.RelatedArticlePolicy;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.story.ArticleStoryQueryService;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기사 상세(브리프): 기사 1건 > 관련 기사 ID(순위 조회 1회) > 관련 기사 묶음 조회 > 대응 모아보기 > 원문 변경 최근 10건 > 같은 사건 보도(#163) > 응답
 * 없는 id 는 RESOURCE_NOT_FOUND, 요약 상태와 무관하게 열림 (요약이 없으면 제목·사실 값·원문 링크)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleDetailQueryService {

    // 상세에 보이는 원문 변경 최대 건수 (첫 채우기 제외, 최근순)
    public static final int MAXIMUM_SHOWN_CHANGE_COUNT = 10;

    private final ArticleRepository articleRepository;
    private final ResponseGuideQueryService responseGuideQueryService;
    private final ArticleChangeRepository articleChangeRepository;
    private final ArticleStoryQueryService articleStoryQueryService;
    private final Clock clock;

    public ArticleDetailResponse findArticleDetail(Long articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new CustomException(ErrorCode.RESOURCE_NOT_FOUND));
        return ArticleDetailResponse.of(article, articleStoryQueryService.findSummary(articleId).orElse(null),
                findRelatedArticles(article), responseGuideQueryService.findResponseGuideSections(article),
                articleChangeRepository.findByArticleIdAndIsBackfillFalseOrderByDetectedAtDescIdAsc(
                        article.getId(), Limit.of(MAXIMUM_SHOWN_CHANGE_COUNT)),
                articleStoryQueryService.findStoryArticles(articleId));
    }

    // 관련 순위대로 ID 를 받은 뒤 한 번에 읽고, 받은 ID 순서로 다시 정렬 (IN 조회는 순서를 지키지 않음)
    private List<Article> findRelatedArticles(Article article) {
        List<Long> relatedArticleIds = articleRepository.findRelatedArticleIds(
                article.getId(),
                RelatedArticlePolicy.toCveIdList(article.getCveId(), article.getTitle()),
                article.getAiAnalysisState().getSubjectName() == null ? "" : article.getAiAnalysisState().getSubjectName(),
                RelatedArticlePolicy.toTopicFillTopic(article.getAiAnalysisState().getTopic()),
                clock.instant().minus(RelatedArticlePolicy.RELATED_ARTICLE_LOOKBACK),
                RelatedArticlePolicy.GENERIC_KEYWORD_ARTICLE_RATIO,
                RelatedArticlePolicy.GENERIC_KEYWORD_MINIMUM_ARTICLE_COUNT,
                RelatedArticlePolicy.MAXIMUM_RELATED_ARTICLE_COUNT);
        if (relatedArticleIds.isEmpty()) {
            return List.of();
        }
        return articleRepository.findAllById(relatedArticleIds).stream()
                .sorted(Comparator.comparingInt(relatedArticle -> relatedArticleIds.indexOf(relatedArticle.getId())))
                .toList();
    }
}
