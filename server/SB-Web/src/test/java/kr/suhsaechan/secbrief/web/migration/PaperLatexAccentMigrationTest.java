package kr.suhsaechan.secbrief.web.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import kr.suhsaechan.secbrief.advisory.paper.PaperTitleKey;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * V0.18.6 마이그레이션 (#200): 이전 스키마(V0.18.5)에 저장된 논문 저자·제목의 LaTeX 악센트 풀기 + 제목 키 다시 계산,
 * 수식 명령만 있는 제목·평문 행은 그대로
 */
class PaperLatexAccentMigrationTest extends PostgresContainerTestSupport {

    private static final String MIGRATION_SCHEMA = "migration_check_0_18_6";
    private static final String PREVIOUS_VERSION = "0.18.5";

    @Test
    void decodesStoredLatexAccentsAndKeepsOtherRows() {
        DataSource dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl() + "&currentSchema=" + MIGRATION_SCHEMA, POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("drop schema if exists " + MIGRATION_SCHEMA + " cascade");

        // 이전 버전까지 > 이슈 예시와 같은 저장값 > 이번 버전까지
        toFlyway(dataSource).target(PREVIOUS_VERSION).load().migrate();
        insertPaper(jdbcTemplate, "2611.00001", "Erd\\H{o}s Graphs", "Felix D\\\"orre, Ivan Saboli\\'c, Jo\\~ao R. Campos 외 2명");
        insertPaper(jdbcTemplate, "2611.00002", "$\\alpha$-Privacy", "Nicol\\'as E. D\\'iaz Ferreyra, Milan \\v{S}alko");
        insertPaper(jdbcTemplate, "2611.00003", "Plain Title", "A Kim");
        toFlyway(dataSource).load().migrate();

        List<Map<String, Object>> papers = jdbcTemplate.queryForList(
                "select title, title_key, author_names from paper order by external_id");
        assertThat(papers).extracting(paper -> paper.get("author_names")).containsExactly(
                "Felix Dörre, Ivan Sabolić, João R. Campos 외 2명", "Nicolás E. Díaz Ferreyra, Milan Šalko", "A Kim");
        assertThat(papers).extracting(paper -> paper.get("title")).containsExactly("Erdős Graphs", "$\\alpha$-Privacy", "Plain Title");
        assertThat(papers.get(0).get("title_key")).isEqualTo(PaperTitleKey.of("Erdős Graphs"));
        assertThat(papers.get(1).get("title_key")).isEqualTo(PaperTitleKey.of("$\\alpha$-Privacy"));
        assertThat(papers.get(2).get("title_key")).isEqualTo("plain-title-key");

        jdbcTemplate.execute("drop schema " + MIGRATION_SCHEMA + " cascade");
    }

    // 평문 행은 제목 키를 일부러 다른 값으로 둠 (안 건드렸는지 확인)
    private static void insertPaper(JdbcTemplate jdbcTemplate, String externalId, String title, String authorNames) {
        String titleKey = title.equals("Plain Title") ? "plain-title-key" : PaperTitleKey.of(title);
        jdbcTemplate.update("insert into paper (source_id, external_id, title_key, title, author_names, author_count, venue_name, "
                + "published_at, collected_at, landing_url) "
                + "select id, ?, ?, ?, ?, 2, 'arXiv 프리프린트', now(), now(), 'https://arxiv.org/abs/' || ? "
                + "from source where code = 'ARXIV_CS_CR'", externalId, titleKey, title, authorNames, externalId);
    }

    private static FluentConfiguration toFlyway(DataSource dataSource) {
        return Flyway.configure().dataSource(dataSource).schemas(MIGRATION_SCHEMA).createSchemas(true)
                .locations("classpath:db/migration");
    }
}
