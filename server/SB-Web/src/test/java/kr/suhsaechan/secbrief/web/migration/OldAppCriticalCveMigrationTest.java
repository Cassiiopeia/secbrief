package kr.suhsaechan.secbrief.web.migration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import javax.sql.DataSource;
import kr.suhsaechan.secbrief.web.support.PostgresContainerTestSupport;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * V0.10.2 마이그레이션 (#124): 세 종류를 모두 켜고 관심 기술이 없는 기기(이전 앱)만 그 밖의 고위험을 끔
 * 관심 기술이 있는 기기(새 앱)·일부 종류만 켠 기기는 그대로
 */
class OldAppCriticalCveMigrationTest extends PostgresContainerTestSupport {

    private static final String MIGRATION_SCHEMA = "migration_check_0_10_2";
    private static final String MIGRATION_VERSION = "0.10.2";
    private static final List<String> ALL_THREE_CATEGORIES = List.of("KISA_URGENT", "KEV", "CRITICAL_CVE");

    @Test
    void turnsOffCriticalCveOnlyForOldAppDevicesWithAllThreeCategories() {
        DataSource dataSource = new DriverManagerDataSource(
                POSTGRES.getJdbcUrl() + "&currentSchema=" + MIGRATION_SCHEMA, POSTGRES.getUsername(), POSTGRES.getPassword());
        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        jdbcTemplate.execute("drop schema if exists " + MIGRATION_SCHEMA + " cascade");

        // 이전 버전까지 > 기기 3대 > 이번 버전까지
        toFlyway(dataSource).target(findPreviousVersion(dataSource)).load().migrate();
        insertDevice(jdbcTemplate, "ExponentPushToken[old-app-all-three]", ALL_THREE_CATEGORIES);
        insertDevice(jdbcTemplate, "ExponentPushToken[new-app-all-three]", ALL_THREE_CATEGORIES);
        jdbcTemplate.update("insert into push_device_interest (push_device_id, kind, code) "
                + "select id, 'FIELD', 'os' from push_device where push_token = ?", "ExponentPushToken[new-app-all-three]");
        insertDevice(jdbcTemplate, "ExponentPushToken[old-app-two]", List.of("KEV", "CRITICAL_CVE"));
        toFlyway(dataSource).target(MIGRATION_VERSION).load().migrate();

        assertThat(categoriesOf(jdbcTemplate, "ExponentPushToken[old-app-all-three]"))
                .containsExactlyInAnyOrder("KISA_URGENT", "KEV");
        assertThat(categoriesOf(jdbcTemplate, "ExponentPushToken[new-app-all-three]"))
                .containsExactlyInAnyOrderElementsOf(ALL_THREE_CATEGORIES);
        assertThat(categoriesOf(jdbcTemplate, "ExponentPushToken[old-app-two]")).containsExactlyInAnyOrder("KEV", "CRITICAL_CVE");

        jdbcTemplate.execute("drop schema " + MIGRATION_SCHEMA + " cascade");
    }

    private static void insertDevice(JdbcTemplate jdbcTemplate, String pushToken, List<String> categories) {
        jdbcTemplate.update("insert into push_device (push_token, platform) values (?, 'ANDROID')", pushToken);
        categories.forEach(category -> jdbcTemplate.update("insert into push_device_alert_category (push_device_id, alert_category) "
                + "select id, ? from push_device where push_token = ?", category, pushToken));
    }

    private static List<String> categoriesOf(JdbcTemplate jdbcTemplate, String pushToken) {
        return jdbcTemplate.queryForList("select c.alert_category from push_device_alert_category c join push_device d "
                + "on d.id = c.push_device_id where d.push_token = ?", String.class, pushToken);
    }

    // 시험 대상 바로 앞 마이그레이션 버전
    private static String findPreviousVersion(DataSource dataSource) {
        MigrationVersion migrationVersion = MigrationVersion.fromVersion(MIGRATION_VERSION);
        return Arrays.stream(toFlyway(dataSource).load().info().all())
                .map(MigrationInfo::getVersion)
                .filter(version -> version.getVersion() != null)
                .filter(version -> migrationVersion.isNewerThan(version.getVersion()))
                .max(Comparator.naturalOrder())
                .orElseThrow()
                .getVersion();
    }

    private static FluentConfiguration toFlyway(DataSource dataSource) {
        return Flyway.configure().dataSource(dataSource).schemas(MIGRATION_SCHEMA).createSchemas(true)
                .locations("classpath:db/migration");
    }
}
