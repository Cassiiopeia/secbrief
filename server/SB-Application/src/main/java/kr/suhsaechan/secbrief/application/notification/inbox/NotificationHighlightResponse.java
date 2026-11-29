package kr.suhsaechan.secbrief.application.notification.inbox;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogEntry;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.constant.CatalogTagKind;
import kr.suhsaechan.secbrief.advisory.entity.Article;

/**
 * 알림함 목록용 요약 (긴급 알림·아침 요약, #124): 대표 제품·회사 이름, 대표 기사 한 줄 결론, 최고 CVSS, 악용 중 포함 여부
 * 저장하지 않고 조회 때 기사에서 계산 (기존 기록도 같은 값), 지워진 기사는 빠짐
 */
public record NotificationHighlightResponse(
        // 대표 기사의 제품·회사: 카탈로그 제품 이름 > AI 가 제목에서 뽑은 이름 > GitHub 권고 패키지, 모르면 null
        String leadSubjectName,
        // 대표 기사 브리핑의 한 줄 결론 (브리핑이 없으면 null)
        String leadOneLine,
        // 남은 기사 중 최고 CVSS (점수 있는 기사가 없으면 null)
        BigDecimal maximumCvssScore,
        // 남은 기사 중 CISA KEV(악용 중) 등재가 있는지
        boolean hasExploitedArticle
) {

    /**
     * 대표 기사 + 남은 기사 전체 > 요약 (대표 기사가 지워졌으면 이름·한 줄 결론 없음)
     */
    public static NotificationHighlightResponse of(Article leadArticle, Collection<Article> articles, TagCatalog catalog) {
        BigDecimal maximumCvssScore = articles.stream()
                .map(Article::getCvssScore)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
        boolean hasExploitedArticle = articles.stream().anyMatch(Article::isKev);
        if (leadArticle == null) {
            return new NotificationHighlightResponse(null, null, maximumCvssScore, hasExploitedArticle);
        }
        String leadOneLine = leadArticle.getSummaryState().hasBrief() ? leadArticle.getSummaryState().getBrief().oneLine() : null;
        return new NotificationHighlightResponse(toSubjectName(leadArticle, catalog), leadOneLine, maximumCvssScore,
                hasExploitedArticle);
    }

    /**
     * 기사 > 제품·회사 표시 이름: 카탈로그 제품 이름 > AI 제목 분석 이름 > GitHub 권고 첫 패키지 (모두 없으면 null)
     */
    static String toSubjectName(Article article, TagCatalog catalog) {
        String productCode = article.getClassificationState().getProductCode();
        return catalog.find(CatalogTagKind.PRODUCT, productCode)
                .map(CatalogEntry::name)
                .or(() -> Optional.ofNullable(toBlankAsNull(article.getAiAnalysisState().getSubjectName())))
                .orElseGet(() -> toBlankAsNull(article.getClassificationState().getPackageName()));
    }

    private static String toBlankAsNull(String text) {
        return text == null || text.isBlank() ? null : text.strip();
    }
}
