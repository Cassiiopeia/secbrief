package kr.suhsaechan.secbrief.web.schema;

import static java.util.stream.Collectors.toMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import kr.suhsaechan.secbrief.advisory.constant.ArticleKind;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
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
 * 논문 스키마 (V0.18.5, #193): 논문 출처 8곳 시드·수집 방식, 연구 분야 시드, 논문 기본값·유일 제약, 드문 출처 감시 끔, 검토 종류
 */
@SpringBootTest
@ActiveProfiles("test")
class PaperSchemaTest extends PostgresContainerTestSupport {

    private static final String INSERT_PAPER = """
            insert into paper (source_id, external_id, title_key, title, venue_name, published_at, collected_at, landing_url)
            values (?, ?, ?, '시험용 가상 논문 제목', 'arXiv 프리프린트', now(), now(), 'https://arxiv.org/abs/0000.00000')
            """;

    @Autowired
    private SourceRepository sourceRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Long arxivSourceId;

    @BeforeEach
    void cleanPapers() {
        jdbcTemplate.update("delete from paper");
        arxivSourceId = sourceRepository.findByCode("ARXIV_CS_CR").orElseThrow().getId();
    }

    @Test
    void seedsPaperSourcesWithPaperCollectorFormats() {
        Map<String, Source> paperSourceByCode = sourceRepository.findAll().stream()
                .filter(Source::isPaperSource)
                .collect(toMap(Source::getCode, source -> source));

        assertThat(paperSourceByCode).containsOnlyKeys("ARXIV_CS_CR", "IACR_EPRINT", "CROSSREF_SECURITY_JOURNALS",
                "ACM_CCS", "USENIX_SECURITY", "IEEE_SP", "NDSS", "KCI_PAPERS");
        assertThat(paperSourceByCode.values()).allMatch(source -> source.getKind() == ArticleKind.PAPER
                && source.getFeedFormat().isPaperFormat() && source.isEnabled());
        assertThat(paperSourceByCode.get("ARXIV_CS_CR").getFeedFormat()).isEqualTo(FeedFormat.ARXIV_RSS);
        assertThat(paperSourceByCode.get("ARXIV_CS_CR").getIntervalMinutes()).isEqualTo(360);
        assertThat(paperSourceByCode.get("ACM_CCS").getFeedFormat()).isEqualTo(FeedFormat.CROSSREF_API);
        assertThat(paperSourceByCode.get("USENIX_SECURITY").getFeedUrl()).contains("{yy}");
        assertThat(paperSourceByCode.get("NDSS").getFeedUrl()).contains("{yyyy}");
        // 초록: arXiv·ePrint 요약, Crossref 학술지 CC 라이선스만, 4대 학회·KCI 제목·링크만
        Map<String, PaperAbstractUse> abstractUseByCode = paperSourceByCode.values().stream()
                .collect(toMap(Source::getCode, Source::getPaperAbstractUse));
        assertThat(abstractUseByCode).containsOnly(
                Map.entry("ARXIV_CS_CR", PaperAbstractUse.SUMMARIZE), Map.entry("IACR_EPRINT", PaperAbstractUse.SUMMARIZE),
                Map.entry("CROSSREF_SECURITY_JOURNALS", PaperAbstractUse.CC_LICENSE_ONLY),
                Map.entry("ACM_CCS", PaperAbstractUse.TITLE_LINK_ONLY), Map.entry("USENIX_SECURITY", PaperAbstractUse.TITLE_LINK_ONLY),
                Map.entry("IEEE_SP", PaperAbstractUse.TITLE_LINK_ONLY), Map.entry("NDSS", PaperAbstractUse.TITLE_LINK_ONLY),
                Map.entry("KCI_PAPERS", PaperAbstractUse.TITLE_LINK_ONLY));
        // 기사 출처는 값 없음
        assertThat(sourceRepository.findAll()).filteredOn(source -> !source.isPaperSource())
                .allMatch(source -> source.getPaperAbstractUse() == null);
    }

    @Test
    void seedsPaperTopicsWithOtherLast() {
        List<String> topicCodes = jdbcTemplate.queryForList(
                "select code from paper_topic order by display_order", String.class);

        assertThat(topicCodes).hasSize(11).startsWith("AI_SECURITY").endsWith("OTHER");
        assertThat(topicCodes).allMatch(code -> code.matches("^[A-Z][A-Z0-9_]{0,31}$"));
    }

    @Test
    void newPaperDefaultsToPendingSummaryAndVisible() {
        jdbcTemplate.update(INSERT_PAPER, arxivSourceId, "0000.00001", "key-1");

        Map<String, Object> row = jdbcTemplate.queryForMap(
                "select summary_status, summary_attempt_count, is_abstract_retained, hidden_at, author_names from paper");

        assertThat(row.get("summary_status")).isEqualTo("PENDING");
        assertThat(row.get("summary_attempt_count")).isEqualTo(0);
        assertThat(row.get("is_abstract_retained")).isEqualTo(false);
        assertThat(row.get("hidden_at")).isNull();
        assertThat(row.get("author_names")).isEqualTo("");
    }

    @Test
    void rejectsSameExternalIdInSameSource() {
        jdbcTemplate.update(INSERT_PAPER, arxivSourceId, "0000.00002", "key-2");

        assertThatThrownBy(() -> jdbcTemplate.update(INSERT_PAPER, arxivSourceId, "0000.00002", "key-3"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void disablesStallAndSurgeMonitorsForRarelyPublishingSources() {
        List<String> disabledTargets = jdbcTemplate.queryForList(
                "select monitor_code || ':' || target_key from health_check_rule where is_enabled = false and updated_by = 'system'",
                String.class);

        assertThat(disabledTargets).contains("SOURCE_STALLED:IEEE_SP", "SOURCE_SURGE:NDSS", "SOURCE_STALLED:KCI_PAPERS")
                .doesNotContain("SOURCE_STALLED:ARXIV_CS_CR");
    }

    @Test
    void addsPaperSummaryReviewKind() {
        Integer kindCount = jdbcTemplate.queryForObject(
                "select count(*) from review_kind where code = 'PAPER_SUMMARY'", Integer.class);

        assertThat(kindCount).isEqualTo(1);
    }
}
