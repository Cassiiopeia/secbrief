package kr.suhsaechan.secbrief.application.notification;

import java.time.Duration;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;

/**
 * 아침 요약 규칙: 기사 묶음 > 분야별 건수(많은 순) > 알림 글 1건 ("오늘 아침 요약: 관심 분야 소식 N건", 분야 짧은 이름 + 건수)
 * 분야가 없거나 카탈로그에서 지운 분야는 other 로 셈
 * 넓히기 (#410): 30건까지만 담고 나머지는 "외 N건", 제품 관심의 대신 글은 따로 문구
 */
public final class MorningDigestPolicy {

    // 아침 요약 대기분 보관 시간 (넘으면 버림: 이틀 전 소식을 아침 요약으로 보내지 않음)
    public static final Duration QUEUE_RETENTION_DURATION = Duration.ofHours(48);
    // 넓히기에서 요약 1건에 담는 글 상한 (30건)
    public static final int MAXIMUM_DIGEST_ARTICLE_COUNT = 30;
    // 본문에 싣는 분야 수
    static final int MAXIMUM_BODY_FIELD_COUNT = 4;
    private static final String FIELD_SEPARATOR = " · ";
    private static final String BODY_SUFFIX = " — 눌러서 한눈에 봐요";

    private MorningDigestPolicy() {
    }

    public static UrgentAlertContent toContent(List<Article> articles, TagCatalog catalog) {
        return toContent(articles, catalog, 0);
    }

    /** omittedCount: 상한을 넘어 담지 않은 글 수 */
    public static UrgentAlertContent toContent(List<Article> articles, TagCatalog catalog, int omittedCount) {
        String body = toFieldCountByCode(articles, catalog).entrySet().stream()
                .limit(MAXIMUM_BODY_FIELD_COUNT)
                .map(fieldCount -> catalog.findShortName(CatalogTagKind.FIELD, fieldCount.getKey()).orElse(fieldCount.getKey())
                        + " " + fieldCount.getValue())
                .collect(Collectors.joining(FIELD_SEPARATOR));
        return new UrgentAlertContent("오늘 아침 요약: 관심 분야 소식 " + articles.size() + "건",
                body + (omittedCount > 0 ? " 외 " + omittedCount + "건" : "") + BODY_SUFFIX, null, articles.size());
    }

    /** 제품 관심의 대신 글 1건 (#410): 고른 제품 글이 아님을 알 수 있는 문구 */
    public static UrgentAlertContent toFallbackContent(Article article, TagCatalog catalog) {
        String fieldCode = toFieldCode(article, catalog);
        String fieldName = catalog.findShortName(CatalogTagKind.FIELD, fieldCode).orElse(fieldCode);
        return new UrgentAlertContent("오늘 아침 요약: 같은 분야 주요 소식 1건",
                "요약에 모인 고른 제품 소식은 없어요 · " + fieldName + BODY_SUFFIX, null, 1);
    }

    /** 상한 안에 담을 글: 상한 이하면 그대로, 넘으면 악용 중 > 주요 > 관심 제품 > 최신 게시 순으로 고름 */
    public static List<Article> toCappedArticles(List<Article> articles, Set<String> productCodes) {
        if (articles.size() <= MAXIMUM_DIGEST_ARTICLE_COUNT) {
            return articles;
        }
        return articles.stream()
                .sorted(Comparator.comparing((Article article) -> !article.isKev())
                        .thenComparing(article -> !article.getClassificationState().isNotable())
                        .thenComparing(article -> !isProductMatched(article, productCodes))
                        .thenComparing(Article::getPublishedAt, Comparator.reverseOrder()))
                .limit(MAXIMUM_DIGEST_ARTICLE_COUNT)
                .toList();
    }

    private static boolean isProductMatched(Article article, Set<String> productCodes) {
        String productCode = article.getClassificationState().getProductCode();
        return productCode != null && productCodes.contains(productCode);
    }

    /** 분야 code > 건수 (건수 많은 순, 같으면 카탈로그 순서) */
    public static Map<String, Long> toFieldCountByCode(List<Article> articles, TagCatalog catalog) {
        Map<String, Long> countByCode = articles.stream()
                .collect(Collectors.groupingBy(article -> toFieldCode(article, catalog), Collectors.counting()));
        List<String> catalogOrder = catalog.findAllByKind(CatalogTagKind.FIELD).stream().map(entry -> entry.code()).toList();
        return countByCode.entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<String, Long> entry) -> entry.getValue()).reversed()
                        .thenComparingInt(entry -> catalogOrder.indexOf(entry.getKey())))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (first, second) -> first,
                        LinkedHashMap::new));
    }

    /** 기사 > 분야 code (없거나 지운 분야면 other) */
    public static String toFieldCode(Article article, TagCatalog catalog) {
        String fieldCode = article.getClassificationState().getFieldCode();
        return catalog.hasCode(CatalogTagKind.FIELD, fieldCode) ? fieldCode : TagCatalog.OTHER_CODE;
    }
}
