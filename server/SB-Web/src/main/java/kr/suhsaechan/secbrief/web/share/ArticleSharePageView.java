package kr.suhsaechan.secbrief.web.share;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import kr.suhsaechan.secbrief.advisory.dto.ArticleSharePreview;

/**
 * 기사 앱 유도 화면 값: 기사 + 공유 주소 + 맛보기 문구·미리보기 설명·그림 주소 + 게시일·CVSS 표기 + 앱 열기 주소
 */
public record ArticleSharePageView(
        ArticleSharePreview article,
        // 공유 주소 (canonical, og:url)
        String pageUrl,
        // 화면 맛보기: 한 줄 결론 (없으면 null, 화면은 앱 안내 문구만)
        String teaser,
        // 링크 미리보기 설명: 한 줄 결론 + 앱 안내 (없으면 앱 안내만)
        String description,
        // 링크 미리보기 그림 1200x630 (/a/{id}/og.png)
        String ogImageUrl,
        String publishedDateLabel,
        // "CVSS 9.8" (점수 없으면 null)
        String cvssLabel,
        // 방문 기기에 맞는 앱 열기 주소 (Android intent, 그 밖 스킴)
        String appOpenUrl
) {

    // 앱이 더 주는 것 한 줄 (화면·미리보기 설명 공통)
    static final String APP_VALUE_LINE = "앱에서 대응 방법과 영향 대상을 확인해요.";
    // 게시일 표기: 2026년 11월 23일 (한국 시간)
    private static final DateTimeFormatter PUBLISHED_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy년 M월 d일").withZone(ZoneId.of("Asia/Seoul"));

    public static ArticleSharePageView of(ArticleSharePreview article, SharePageLinks sharePageLinks, ShareVisitor visitor) {
        String teaser = article.hasOneLine() ? article.oneLine() : null;
        return new ArticleSharePageView(
                article,
                sharePageLinks.toArticlePageUrl(article.articleId()),
                teaser,
                teaser == null ? APP_VALUE_LINE : teaser + " " + APP_VALUE_LINE,
                sharePageLinks.toArticleOgImageUrl(article.articleId()),
                article.publishedAt() == null ? null : PUBLISHED_DATE_FORMATTER.format(article.publishedAt()),
                toCvssLabel(article.cvssScore()),
                visitor.toAppOpenUrl(sharePageLinks.toAppArticleUrl(article.articleId()),
                        sharePageLinks.toAndroidArticleIntentUrl(article.articleId())));
    }

    /** CVSS 점수 > 표기 (소수 1자리, 예: CVSS 9.8) */
    static String toCvssLabel(BigDecimal cvssScore) {
        return cvssScore == null ? null : "CVSS " + cvssScore.setScale(1, RoundingMode.HALF_UP).toPlainString();
    }
}
