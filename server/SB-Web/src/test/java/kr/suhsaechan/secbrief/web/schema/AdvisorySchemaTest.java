package kr.suhsaechan.secbrief.web.schema;

import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.AiStatus;
import kr.suhsaechan.secbrief.advisory.constant.ArticleTopicCode;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.advisory.repository.SourceRepository;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 스키마 검증: Flyway 적용 > JPA validate 통과, 출처 시드 7건, 기사 기본값·유일 제약
 */
@SpringBootTest
@ActiveProfiles("test")
class AdvisorySchemaTest extends PostgresContainerTestSupport {

    private static final String INSERT_ARTICLE_WITHOUT_AI_COLUMNS = """
            insert into article (source_id, kind, title, original_url, publisher_name, published_at,
                                 is_published_at_estimated, region, is_kev, is_urgent, collected_at, cve_id)
            values (?, 'NEWS', '테스트 제목', ?, '테스트 게시자', now(), false, 'DOMESTIC', false, false, now(), ?)
            """;

    @Autowired
    private SourceRepository sourceRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long kisaSourceId;

    @BeforeEach
    void cleanArticlesAndFindSource() {
        jdbcTemplate.update("delete from article");
        kisaSourceId = sourceRepository.findByCode("KISA").orElseThrow().getId();
    }

    @Test
    void flywayMigratesAndJpaValidatesSchema() {
        // 컨텍스트가 뜨면 ddl-auto=validate 통과
        // 출처 시드 37건: 공지·취약점·뉴스 15건 + 보안 전문 매체 14건 (#192) + 논문 출처 8건 (#193, PaperSchemaTest)
        assertThat(sourceRepository.count()).isEqualTo(37);
    }

    @Test
    void seedsEnabledSourcesWithSpecIntervals() {
        Map<String, Integer> intervalByCode = sourceRepository.findAllByIsEnabledTrueOrderByIdAsc().stream()
                .filter(source -> !source.isPaperSource())
                .collect(toMap(Source::getCode, Source::getIntervalMinutes));

        // Map.of 는 10쌍까지라 ofEntries 사용
        assertThat(intervalByCode).containsExactlyInAnyOrderEntriesOf(Map.ofEntries(
                Map.entry("KISA", 30), Map.entry("CISA_KEV", 360), Map.entry("NVD", 120), Map.entry("DAILYSECU", 30),
                Map.entry("THE_HACKER_NEWS", 30), Map.entry("BLEEPING_COMPUTER", 30), Map.entry("GHSA", 120),
                Map.entry("KISA_VULNERABILITY", 60), Map.entry("KISA_REPORT", 120), Map.entry("KISA_ALERT_LEVEL", 60),
                Map.entry("UBUNTU_USN", 120), Map.entry("DEBIAN_DSA", 120), Map.entry("REDHAT_RHSA", 120),
                Map.entry("NODEJS_SECURITY", 360), Map.entry("GHSA_HIGH", 120),
                // 보안 전문 매체 14곳 (#192): 하루 1건 안팎인 곳 60분
                Map.entry("BOANNEWS", 30), Map.entry("SECURITY_WEEK", 30), Map.entry("DARK_READING", 30),
                Map.entry("THE_RECORD", 30), Map.entry("HELP_NET_SECURITY", 30), Map.entry("KREBS_ON_SECURITY", 60),
                Map.entry("CYBERSCOOP", 30), Map.entry("SANS_ISC", 60), Map.entry("THE_REGISTER_SECURITY", 30),
                Map.entry("ARS_TECHNICA_SECURITY", 60), Map.entry("WIRED_SECURITY", 60), Map.entry("CSO_ONLINE", 30),
                Map.entry("INFOSECURITY_MAGAZINE", 30), Map.entry("SCHNEIER_ON_SECURITY", 60)));
    }

    @Test
    void seedFeedFormatsMatchCollectorTypes() {
        assertThat(sourceRepository.findByCode("NVD").orElseThrow().getFeedFormat()).isEqualTo(FeedFormat.NVD_API);
        assertThat(sourceRepository.findByCode("CISA_KEV").orElseThrow().getFeedFormat())
                .isEqualTo(FeedFormat.CISA_KEV_JSON);
        assertThat(sourceRepository.findByCode("GHSA").orElseThrow().getFeedFormat()).isEqualTo(FeedFormat.GHSA_API);
    }

    @Test
    void newArticleDefaultsToPendingGeneral() {
        // topic·ai 컬럼 없이 insert > DB 기본값 적용
        jdbcTemplate.update(INSERT_ARTICLE_WITHOUT_AI_COLUMNS, kisaSourceId, "https://example.kr/default", null);

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select topic, ai_status, ai_attempt_count from article where original_url = ?",
                "https://example.kr/default");

        assertThat(row.get("topic")).isEqualTo("GENERAL");
        assertThat(row.get("ai_status")).isEqualTo(AiStatus.PENDING.name());
        assertThat(row.get("ai_attempt_count")).isEqualTo(0);
    }

    @Test
    void rejectsDuplicateOriginalUrl() {
        jdbcTemplate.update(INSERT_ARTICLE_WITHOUT_AI_COLUMNS, kisaSourceId, "https://example.kr/duplicate", null);

        assertThatThrownBy(() -> jdbcTemplate.update(
                INSERT_ARTICLE_WITHOUT_AI_COLUMNS, kisaSourceId, "https://example.kr/duplicate", null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void allowsManyArticlesWithoutCveId() {
        jdbcTemplate.update(INSERT_ARTICLE_WITHOUT_AI_COLUMNS, kisaSourceId, "https://example.kr/no-cve-1", null);
        jdbcTemplate.update(INSERT_ARTICLE_WITHOUT_AI_COLUMNS, kisaSourceId, "https://example.kr/no-cve-2", null);

        Integer articleCount = jdbcTemplate.queryForObject("select count(*) from article", Integer.class);

        assertThat(articleCount).isEqualTo(2);
    }

    // 주제 code 는 article.topic 값 그대로 (예전 enum 이름), 일반은 늘 보임 (#144)
    @Test
    void topicCatalogKeepsExistingTopicValues() {
        List<String> topicCodes = jdbcTemplate.queryForList("select code from catalog_topic", String.class);
        Boolean isGeneralVisible = jdbcTemplate.queryForObject(
                "select is_visible from catalog_topic where code = 'GENERAL'", Boolean.class);

        assertThat(topicCodes).contains("VULNERABILITY", "REMOTE_ACCESS", "SUPPLY_CHAIN", "EVENT", "GENERAL");
        assertThat(topicCodes).allMatch(ArticleTopicCode::isValidCode);
        assertThat(isGeneralVisible).isTrue();
    }
}
