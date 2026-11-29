package kr.suhsaechan.secbrief.application.review.catalog;

import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTagService;
import kr.suhsaechan.secbrief.application.admin.catalog.AdminCatalogTopicService;
import kr.suhsaechan.secbrief.common.review.ReviewItemRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 분류 후보 처리기 빈 3개 (review_kind CATALOG_TOPIC · CATALOG_FIELD · CATALOG_PRODUCT)
 */
@Configuration
public class CatalogReviewKindHandlerConfig {

    @Bean
    CatalogReviewKindHandler catalogTopicReviewKindHandler(ReviewItemRepository reviewItemRepository,
                                                           ArticleRepository articleRepository,
                                                           AdminCatalogTagService adminCatalogTagService,
                                                           AdminCatalogTopicService adminCatalogTopicService) {
        return new CatalogReviewKindHandler(CatalogTagKind.TOPIC, reviewItemRepository, articleRepository,
                adminCatalogTagService, adminCatalogTopicService);
    }

    @Bean
    CatalogReviewKindHandler catalogFieldReviewKindHandler(ReviewItemRepository reviewItemRepository,
                                                           ArticleRepository articleRepository,
                                                           AdminCatalogTagService adminCatalogTagService,
                                                           AdminCatalogTopicService adminCatalogTopicService) {
        return new CatalogReviewKindHandler(CatalogTagKind.FIELD, reviewItemRepository, articleRepository,
                adminCatalogTagService, adminCatalogTopicService);
    }

    @Bean
    CatalogReviewKindHandler catalogProductReviewKindHandler(ReviewItemRepository reviewItemRepository,
                                                             ArticleRepository articleRepository,
                                                             AdminCatalogTagService adminCatalogTagService,
                                                             AdminCatalogTopicService adminCatalogTopicService) {
        return new CatalogReviewKindHandler(CatalogTagKind.PRODUCT, reviewItemRepository, articleRepository,
                adminCatalogTagService, adminCatalogTopicService);
    }
}
