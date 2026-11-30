package kr.suhsaechan.secbrief.web.support;

import java.math.BigDecimal;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.constant.ArticleImportance;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import org.springframework.boot.test.context.TestComponent;

/**
 * 조회 테스트용 기사 저장: 게시일·종류·지역·주제·긴급을 정해 1건 저장 (링크는 매번 다름)
 */
@TestComponent
public class ArticleTestWriter {

    private final ArticleRepository articleRepository;
    private final SourceRepository sourceRepository;
    private int savedCount;

    public ArticleTestWriter(ArticleRepository articleRepository, SourceRepository sourceRepository) {
        this.articleRepository = articleRepository;
        this.sourceRepository = sourceRepository;
    }

    public Article saveArticle(Instant publishedAt, ArticleKind kind, ArticleRegion region, String topic, boolean isUrgent) {
        savedCount++;
        Source source = sourceRepository.findByCode(toSourceCode(kind, region)).orElseThrow();
        Article article = Article.create(source, new ArticleDraft(kind, region, "테스트 기사 " + savedCount,
                "https://example.test/articles/" + System.nanoTime() + "-" + savedCount, source.getDisplayName(),
                publishedAt, false, null, isUrgent ? new BigDecimal("9.8") : null, isUrgent ? "3.1" : null,
                false, isUrgent), publishedAt);
        if (!"GENERAL".equals(topic)) {
            article.applyAiAnalysis(topic, null, ArticleImportance.ROUTINE, null);
        }
        return articleRepository.save(article);
    }

    /**
     * 출처·제목을 정해 1건 저장 (경보단계 글, KEV 등재 등): 종류·지역은 출처 값, 긴급은 주어진 값 그대로
     */
    public Article saveSourceArticle(String sourceCode, String title, Instant publishedAt, boolean isUrgent) {
        savedCount++;
        Source source = sourceRepository.findByCode(sourceCode).orElseThrow();
        return articleRepository.save(Article.create(source, new ArticleDraft(source.getKind(), source.getRegion(), title,
                "https://example.test/articles/" + System.nanoTime() + "-" + savedCount, source.getDisplayName(),
                publishedAt, false, null, null, null, false, isUrgent), publishedAt));
    }

    public Article saveNews(Instant publishedAt, String topic) {
        return saveArticle(publishedAt, ArticleKind.NEWS, ArticleRegion.DOMESTIC, topic, false);
    }

    private static String toSourceCode(ArticleKind kind, ArticleRegion region) {
        return switch (kind) {
            case NEWS -> region == ArticleRegion.DOMESTIC ? SourceCode.DAILYSECU : SourceCode.THE_HACKER_NEWS;
            case ADVISORY -> SourceCode.KISA;
            case VULNERABILITY -> SourceCode.NVD;
            // 논문 출처는 기사를 쓰지 않음 (#193)
            case PAPER -> throw new IllegalArgumentException("paper sources have no articles");
        };
    }
}
