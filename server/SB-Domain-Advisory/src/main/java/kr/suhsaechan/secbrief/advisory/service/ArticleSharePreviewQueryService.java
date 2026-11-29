package kr.suhsaechan.secbrief.advisory.service;

import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalogProvider;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 공유 미리보기 기사 조회: 기사 1건 + 분야 짧은 이름(카탈로그) > 미리보기 값 (없는 id 는 빈 값, 페이지가 404 화면으로 처리)
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ArticleSharePreviewQueryService {

    private final ArticleRepository articleRepository;
    private final TagCatalogProvider tagCatalogProvider;

    public Optional<ArticleSharePreview> findSharePreview(Long articleId) {
        return articleRepository.findById(articleId)
                .map(article -> ArticleSharePreview.from(article, findTopicLabel(article)));
    }

    // 분야 code > 짧은 이름 (분류 전·기타·카탈로그에 없으면 null)
    private String findTopicLabel(Article article) {
        String fieldCode = article.getClassificationState().getFieldCode();
        if (fieldCode == null || TagCatalog.OTHER_CODE.equals(fieldCode)) {
            return null;
        }
        return tagCatalogProvider.getCatalog().findShortName(CatalogTagKind.FIELD, fieldCode).orElse(null);
    }
}
