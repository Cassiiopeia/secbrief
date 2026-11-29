package kr.suhsaechan.secbrief.web.advisory;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import kr.suhsaechan.secbrief.advisory.constant.ArticleRegion;
import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import kr.suhsaechan.secbrief.advisory.dto.ArticleResponse;
import kr.suhsaechan.secbrief.advisory.entity.Article;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.policy.ArticleDraft;
import kr.suhsaechan.secbrief.advisory.policy.RelatedArticlePolicy;
import kr.suhsaechan.secbrief.advisory.repository.ArticleRepository;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.advisory.service.ArticleDetailQueryService;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 공지 관련 기사 관련성 (#136): 흔한 키워드("보안 업데이트")·취약점 주제만 같은 기사는 채우지 않음, 드문 키워드·같은 제품은 그대로
 * 예: Debian dnsdist 공지(1681)에 Red Hat 커널·ruby 공지 6건이 붙던 문제
 */
@SpringBootTest
@ActiveProfiles("test")
class RelatedArticleRelevanceTest extends PostgresContainerTestSupport {

    private static final String GENERIC_KEYWORD = "보안 업데이트";
    // 흔한 키워드 기준(최소 20건)을 넘기는 다른 공지 수
    private static final int GENERIC_KEYWORD_ARTICLE_COUNT = RelatedArticlePolicy.GENERIC_KEYWORD_MINIMUM_ARTICLE_COUNT + 5;

    @Autowired
    private ArticleDetailQueryService articleDetailQueryService;
    @Autowired
    private ArticleRepository articleRepository;
    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final Instant now = Instant.now();
    private int savedCount;

    @BeforeEach
    void clearArticles() {
        articleRepository.deleteAll();
    }

    @Test
    void skipsGenericKeywordAndVulnerabilityTopicOnlyMatches() {
        Long dnsdistNoticeId = saveAdvisory(SourceCode.DEBIAN_DSA, "DSA-6664-1 dnsdist - security update", "dnsdist", now);
        addKeywords(dnsdistNoticeId, "dnsdist", GENERIC_KEYWORD);
        for (int index = 0; index < GENERIC_KEYWORD_ARTICLE_COUNT; index++) {
            Long redHatNoticeId = saveAdvisory(SourceCode.REDHAT_RHSA, "RHSA-2026:10" + index + ": kernel security update",
                    "Red Hat Enterprise Linux", now.minus(Duration.ofHours(index + 1)));
            addKeywords(redHatNoticeId, GENERIC_KEYWORD);
        }

        assertThat(articleDetailQueryService.findArticleDetail(dnsdistNoticeId).relatedItems()).isEmpty();
    }

    @Test
    void keepsRareKeywordAndSameSubjectMatches() {
        Long dnsdistNoticeId = saveAdvisory(SourceCode.DEBIAN_DSA, "DSA-6664-1 dnsdist - security update", "dnsdist", now);
        addKeywords(dnsdistNoticeId, "dnsdist", GENERIC_KEYWORD);
        Long sameSubjectId = saveAdvisory(SourceCode.UBUNTU_USN, "USN-8000-1: dnsdist vulnerability", "dnsdist",
                now.minus(Duration.ofHours(1)));
        Long rareKeywordId = saveAdvisory(SourceCode.THE_HACKER_NEWS, "PowerDNS dnsdist flaw lets attackers crash resolvers",
                "PowerDNS", now.minus(Duration.ofHours(2)));
        addKeywords(rareKeywordId, "dnsdist");
        for (int index = 0; index < GENERIC_KEYWORD_ARTICLE_COUNT; index++) {
            addKeywords(saveAdvisory(SourceCode.REDHAT_RHSA, "RHSA-2026:20" + index + ": ruby security update", "Red Hat",
                    now.minus(Duration.ofHours(index + 3))), GENERIC_KEYWORD);
        }

        assertThat(articleDetailQueryService.findArticleDetail(dnsdistNoticeId).relatedItems())
                .extracting(ArticleResponse::id).containsExactly(sameSubjectId, rareKeywordId);
    }

    private Long saveAdvisory(String sourceCode, String title, String subjectName, Instant publishedAt) {
        Source source = sourceRepository.findByCode(sourceCode).orElseThrow();
        savedCount++;
        Article article = articleRepository.save(Article.create(source, new ArticleDraft(source.getKind(), ArticleRegion.OVERSEAS,
                title, "https://example.test/relevance/" + savedCount, source.getDisplayName(), publishedAt, false, null, null,
                null, false, false), publishedAt));
        jdbcTemplate.update("update article set subject_name = ?, topic = 'VULNERABILITY' where id = ?", subjectName, article.getId());
        return article.getId();
    }

    private void addKeywords(Long articleId, String... keywords) {
        for (String keyword : keywords) {
            jdbcTemplate.update("insert into article_keyword (article_id, keyword) values (?, ?)", articleId, keyword);
        }
    }
}
