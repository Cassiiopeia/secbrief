package kr.suhsaechan.secbrief.advisory.dto;

import java.math.BigDecimal;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.ArticleSummaryState;

/**
 * 공유 미리보기(앱 유도 페이지·링크 미리보기 그림)용 기사 1건: 한국어 제목, 한 줄 결론(맛보기), 출처 이름·게시일, 분야·CVSS·KEV
 * 원문 링크·원문 제목·무슨 일·기사 본문은 싣지 않음 (원문은 앱 기사 상세에서, #126)
 */
public record ArticleSharePreview(
        Long articleId,
        // 번역 제목 > 없으면 원문 제목
        String title,
        // 브리핑이 없으면 null
        String oneLine,
        String sourceName,
        Instant publishedAt,
        // 기술 분야 짧은 이름 (분류 전·기타면 null)
        String topicLabel,
        // NVD 기본 점수 (CVE 항목만, 없으면 null)
        BigDecimal cvssScore,
        boolean isKev
) {

    /** 기사 + 분야 짧은 이름(카탈로그에서 찾은 값, 없으면 null) > 미리보기 값 */
    public static ArticleSharePreview from(Article article, String topicLabel) {
        String translatedTitle = article.getAiAnalysisState().getTranslatedTitle();
        boolean hasTranslatedTitle = translatedTitle != null && !translatedTitle.isBlank();
        ArticleSummaryState summaryState = article.getSummaryState();
        return new ArticleSharePreview(
                article.getId(),
                hasTranslatedTitle ? translatedTitle : article.getTitle(),
                summaryState.hasBrief() ? summaryState.getOneLine() : null,
                toSourceName(article),
                article.getPublishedAt(),
                topicLabel,
                article.getCvssScore(),
                article.isKev());
    }

    public boolean hasOneLine() {
        return oneLine != null && !oneLine.isBlank();
    }

    // 게시자 이름(앱 상세와 같은 값) > 없으면 출처 표시 이름
    private static String toSourceName(Article article) {
        String publisherName = article.getPublisherName();
        return publisherName != null && !publisherName.isBlank() ? publisherName : article.getSource().getDisplayName();
    }
}
