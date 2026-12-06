package kr.suhsaechan.secbrief.application.ai;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysis;
import kr.suhsaechan.secbrief.advisory.ai.ArticleTitleAnalysisPolicy;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.ArticleCatalogProposalService;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogNameResolution;
import kr.suhsaechan.secbrief.advisory.catalog.proposal.CatalogNameResolver;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassificationService;
import kr.suhsaechan.secbrief.advisory.constant.AiStatus;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.repository.ArticleEmbeddingRepository;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 결과 기록: 성공(번역·이름·키워드 검증 > 주제·분야 이름 판정 > 반영 > 키워드 교체 > 분류 > 새 분류 후보) / 실패(시도 횟수 +1, 키워드 비움, 마지막 실패면 규칙으로 분류), 건마다 짧은 트랜잭션
 * API 호출 동안에는 트랜잭션을 잡지 않음
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ArticleAiResultRecorder {

    private final ArticleRepository articleRepository;
    private final ArticleEmbeddingRepository articleEmbeddingRepository;
    private final ArticleClassificationService articleClassificationService;
    private final ArticleCatalogProposalService articleCatalogProposalService;
    private final TagCatalogProvider tagCatalogProvider;

    /**
     * 번역은 검증 통과분만 (원문에 없는 숫자열 등은 버리고 주제만 반영), 키워드도 검증 통과분으로 교체
     * 주제·분야는 먼저 기존 목록에서 (별칭 포함), 맞는 게 없으면 일반·AI 값 그대로 두고 새 이름을 후보로 (#144)
     */
    @Transactional
    public void recordSuccess(Long articleId, ArticleTitleAnalysis analysis) {
        Article article = articleRepository.findById(articleId).orElseThrow();
        String acceptedTranslatedTitle = ArticleTitleAnalysisPolicy.toAcceptedTranslation(
                article.getTitle(), article.getRegion(), analysis.translatedTitle());
        logRejectedTranslation(article, analysis.translatedTitle(), acceptedTranslatedTitle);
        String acceptedSubjectName = ArticleTitleAnalysisPolicy.toAcceptedSubjectName(
                article.getTitle(), analysis.subjectName());
        List<String> acceptedKeywords = ArticleTitleAnalysisPolicy.toAcceptedKeywords(
                article.getTitle(), analysis.keywords());
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        CatalogNameResolution topicResolution =
                CatalogNameResolver.resolveTopic(analysis.topicCode(), analysis.newTopicName(), catalog);
        CatalogNameResolution fieldResolution =
                CatalogNameResolver.resolveField(analysis.fieldCode(), analysis.newFieldName(), catalog);
        article.applyAiAnalysis(topicResolution.code(), acceptedTranslatedTitle, analysis.importance(), acceptedSubjectName);
        article.replaceKeywords(acceptedKeywords);
        // 분류: 제목 속 이름이 정해진 뒤 (AI 분야는 규칙으로 못 정할 때만 씀, #93)
        article.changeAiFieldCode(fieldResolution.code());
        articleClassificationService.classify(article);
        articleCatalogProposalService.recordFor(article, topicResolution, fieldResolution);
        // 임베딩 입력(번역 제목·키워드)이 바뀜: AI 대기 기한을 넘겨 원문 제목만으로 만든 임베딩이 있으면 지워 다시 만들게 함
        articleEmbeddingRepository.deleteByArticleId(articleId);
    }

    // AI 번역이 있는데 버려진 건: 이유(숫자·한자 등)를 로그로 (원인 추적용)
    private void logRejectedTranslation(Article article, String translatedTitle, String acceptedTranslatedTitle) {
        if (acceptedTranslatedTitle != null || translatedTitle == null || translatedTitle.isBlank()
                || article.getRegion() != ArticleRegion.OVERSEAS) {
            return;
        }
        log.info("[article title analysis] translation rejected : article={}, reason={}", article.getId(),
                ArticleTitleAnalysisPolicy.toTranslationRejectionReason(article.getTitle(), article.getRegion(), translatedTitle));
    }

    @Transactional
    public void recordFailure(Long articleId) {
        Article article = articleRepository.findById(articleId).orElseThrow();
        article.recordAiFailure();
        // 더 시도하지 않으면 규칙만으로 분류 (알림 판정이 기다리지 않게)
        if (article.getAiAnalysisState().getStatus() == AiStatus.FAILED) {
            articleClassificationService.classify(article);
        }
    }
}
