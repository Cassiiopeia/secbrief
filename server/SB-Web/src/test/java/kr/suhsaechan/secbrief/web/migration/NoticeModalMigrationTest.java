package kr.suhsaechan.secbrief.web.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import javax.sql.DataSource;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * V0.10.4 마이그레이션 (#130): 기존 공지에 표시 설정 기본값 행(모달 꺼짐·판 1), 긴급 알림 기록에는 행 없음
 * 같은 배포에 묶인 V0.10.3(#129) > V0.10.4 > V0.10.5(#134~#136)가 이 순서로 모두 성공
 */
class NoticeModalMigrationTest extends PostgresContainerTestSupport {

    private static final String MIGRATION_SCHEMA = "migration_check_0_10_4";
    // 같은 배포에 함께 나가는 마이그레이션 3개 (버전 순)
    private static final List<String> SAME_RELEASE_VERSIONS = List.of("0.10.3", "0.10.4", "0.10.5");

    @Test
    void backfillsDisplayRowsForExistingNoticesAndAppliesSameReleaseMigrationsInOrder() {
        DataSource dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl() + "&currentSchema=" + MIGRATION_SCHEMA, POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("drop schema if exists " + MIGRATION_SCHEMA + " cascade");

        // V0.10.3 까지 > 공지 1건·긴급 알림 1건 > 나머지 전부
        toFlyway(dataSource).target(SAME_RELEASE_VERSIONS.get(0)).load().migrate();
        jdbcTemplate.update("insert into notification (kind, title, body, link_url) values ('NOTICE', '이전 공지', '본문', 'https://example.test')");
        jdbcTemplate.update("insert into notification (kind, alert_category, title, body) values ('ALERT', 'KEV', '긴급', '본문')");
        toFlyway(dataSource).load().migrate();

        assertThat(jdbcTemplate.queryForList("select n.kind from notice_display d join notification n on n.id = d.notification_id",
                String.class)).containsExactly("NOTICE");
        assertThat(jdbcTemplate.queryForMap("select is_modal_enabled, content_version, target_platform, priority, "
                + "modal_shown_count from notice_display"))
                .containsEntry("is_modal_enabled", false).containsEntry("content_version", 1)
                .containsEntry("target_platform", "ALL").containsEntry("priority", 0).containsEntry("modal_shown_count", 0L);

        // 적용 기록: 3개 모두 성공, 적용 순서 = 버전 순
        List<String> appliedSameReleaseVersions = Arrays.stream(toFlyway(dataSource).load().info().applied())
                .filter(migrationInfo -> migrationInfo.getVersion() != null)
                .filter(migrationInfo -> SAME_RELEASE_VERSIONS.contains(migrationInfo.getVersion().getVersion()))
                .peek(migrationInfo -> assertThat(migrationInfo.getState()).isEqualTo(MigrationState.SUCCESS))
                .sorted((left, right) -> Integer.compare(left.getInstalledRank(), right.getInstalledRank()))
                .map(MigrationInfo::getVersion)
                .map(version -> version.getVersion())
                .toList();
        assertThat(appliedSameReleaseVersions).isEqualTo(SAME_RELEASE_VERSIONS);

        jdbcTemplate.execute("drop schema " + MIGRATION_SCHEMA + " cascade");
    }

    private static FluentConfiguration toFlyway(DataSource dataSource) {
        return Flyway.configure().dataSource(dataSource).schemas(MIGRATION_SCHEMA).createSchemas(true)
                .locations("classpath:db/migration");
    }
}
