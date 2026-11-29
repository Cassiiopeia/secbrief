package kr.suhsaechan.secbrief.web.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.application.admin.interest.AdminClassificationRow;
import kr.suhsaechan.secbrief.application.admin.interest.AdminClassificationSourceCounts;
import kr.suhsaechan.secbrief.application.admin.interest.AdminInterestQueryRepository;
import kr.suhsaechan.secbrief.web.support.ArticleTestWriter;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 관심 기술·분류 화면 분야 집계 (DB, #160): 뉴스는 기술 분야를 쓰지 않아 분야 분포·분류 근거에서 빠짐
 */
@SpringBootTest
@ActiveProfiles("test")
class AdminInterestFieldCountTest extends PostgresContainerTestSupport {

    @Autowired
    private AdminInterestQueryRepository adminInterestQueryRepository;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void clearArticles() {
        articleRepository.deleteAll();
    }

    @Test
    void countsOnlyNonNewsArticles() {
        ArticleTestWriter articleTestWriter = new ArticleTestWriter(articleRepository, sourceRepository);
        Instant now = Instant.now();
        Article news = articleTestWriter.saveNews(now, "GENERAL");
        Article advisory = articleTestWriter.saveArticle(now, ArticleKind.ADVISORY, ArticleRegion.DOMESTIC, "VULNERABILITY", false);
        classifyAs(news, "other", "NONE");
        classifyAs(advisory, "os", "KEYWORD");

        Instant since = now.minus(1, ChronoUnit.DAYS);
        List<AdminClassificationRow> fieldRows = adminInterestQueryRepository.countByField(since);
        AdminClassificationSourceCounts sourceCounts = adminInterestQueryRepository.countByClassificationSource(since);

        assertThat(fieldRows).extracting(AdminClassificationRow::fieldCode).containsExactly("os");
        assertThat(sourceCounts.noneCount()).isZero();
        assertThat(sourceCounts.keywordCount()).isEqualTo(1);
    }

    private void classifyAs(Article article, String fieldCode, String fieldSource) {
        jdbcTemplate.update("update article set field_code = ?, field_source = ?, classified_at = now() where id = ?",
                fieldCode, fieldSource, article.getId());
    }
}
