package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.classification.ArticleClassifier;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.constant.ClassificationSource;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기사의 새 분류 후보 기록: 주제 후보 > 분야 후보(뉴스 밖, 규칙·AI 모두 못 정함) > 제품 후보(뉴스 밖, 제품 미연결 + 제목 속 이름)
 * 기사 1건(AI 결과 기록 때, 분류 다음) / 기존 기사에서 제품 후보 모으기(관리자)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArticleCatalogProposalService {

    private final CatalogProposalRecorder catalogProposalRecorder;
    private final ArticleRepository articleRepository;
    private final TagCatalogProvider tagCatalogProvider;

    /** 1건 (호출부 트랜잭션 안, 분류를 마친 기사) */
    public void recordFor(Article article, CatalogNameResolution topicResolution, CatalogNameResolution fieldResolution) {
        if (topicResolution.hasProposal()) {
            catalogProposalRecorder.record(CatalogTagKind.TOPIC, topicResolution.proposalName(),
                    CatalogProposalSource.AI, article.getId());
        }
        if (!isTechnologyClassified(article)) {
            return;
        }
        if (fieldResolution.hasProposal()
                && article.getClassificationState().getFieldSource() == ClassificationSource.NONE) {
            catalogProposalRecorder.record(CatalogTagKind.FIELD, fieldResolution.proposalName(),
                    CatalogProposalSource.AI, article.getId());
        }
        if (article.getClassificationState().getProductCode() == null) {
            recordProductProposal(article.getId(), article.getAiAnalysisState().getSubjectName(),
                    tagCatalogProvider.getCatalog());
        }
    }

    /** 기존 기사에서 제품 후보 모으기 (뉴스 밖, 분류 마침, 제품 미연결, 제목 속 이름 있음), 반환은 살펴본 기사 수 */
    @Transactional
    public int collectProductProposals() {
        TagCatalog catalog = tagCatalogProvider.getCatalog();
        int checkedCount = 0;
        for (ProductProposalTargetRow targetRow : articleRepository.findProductProposalTargets(ArticleKind.NEWS)) {
            if (!ArticleClassifier.isClassifiedSource(targetRow.sourceCode())) {
                continue;
            }
            recordProductProposal(targetRow.articleId(), targetRow.subjectName(), catalog);
            checkedCount++;
        }
        log.info("[catalog proposal] product proposals collected : articles={}", checkedCount);
        return checkedCount;
    }

    private void recordProductProposal(long articleId, String subjectName, TagCatalog catalog) {
        CatalogNameResolution productResolution = CatalogNameResolver.resolveProduct(subjectName, catalog);
        if (productResolution.hasProposal()) {
            catalogProposalRecorder.record(CatalogTagKind.PRODUCT, productResolution.proposalName(),
                    CatalogProposalSource.SUBJECT, articleId);
        }
    }

    // 분야·제품을 쓰는 기사: 뉴스 아님 + 분류하는 출처
    private static boolean isTechnologyClassified(Article article) {
        return article.getKind() != ArticleKind.NEWS && ArticleClassifier.isClassifiedSource(article.getSource().getCode());
    }
}
