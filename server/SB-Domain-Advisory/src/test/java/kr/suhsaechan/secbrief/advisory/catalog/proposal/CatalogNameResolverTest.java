package kr.suhsaechan.secbrief.advisory.catalog.proposal;

import static org.assertj.core.api.Assertions.assertThat;

import kr.suhsaechan.secbrief.advisory.catalog.CatalogNameNormalizer;
import kr.suhsaechan.secbrief.advisory.catalog.CatalogTermMatcher;
import kr.suhsaechan.secbrief.advisory.catalog.TagCatalog;
import kr.suhsaechan.secbrief.advisory.support.CatalogSeedFixtures;
import org.junit.jupiter.api.Test;

/**
 * "먼저 기존 목록, 없으면 후보" 판정 (운영 시드 카탈로그): 주제·분야·제품, 이름 비교 값, 낱말 더하기
 */
class CatalogNameResolverTest {

    private static final TagCatalog SEED_CATALOG = CatalogSeedFixtures.seedCatalog();

    @Test
    void keepsExistingTopicAndIgnoresNewName() {
        assertThat(CatalogNameResolver.resolveTopic("RANSOMWARE", "랜섬웨어 공격", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("RANSOMWARE", null));
    }

    @Test
    void routesNewTopicNameMatchingAliasToExistingTopic() {
        // 별칭 "공급망 공격" (공백 무시 비교)
        assertThat(CatalogNameResolver.resolveTopic("GENERAL", "공급망공격", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("SUPPLY_CHAIN", null));
    }

    @Test
    void proposesUnknownTopicNameKeepingGeneral() {
        assertThat(CatalogNameResolver.resolveTopic("GENERAL", " 악성코드 ", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("GENERAL", "악성코드"));
        assertThat(CatalogNameResolver.resolveTopic("GENERAL", null, SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("GENERAL", null));
    }

    @Test
    void readsLooseProviderTopicValueAsName() {
        // 엄격하지 않은 제공자: 예전 앱 값·목록 밖 값
        assertThat(CatalogNameResolver.resolveTopic("remoteAccess", null, SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("REMOTE_ACCESS", null));
        assertThat(CatalogNameResolver.resolveTopic("malware", null, SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("GENERAL", "malware"));
    }

    @Test
    void resolvesFieldByExistingCodeThenNameThenProposal() {
        assertThat(CatalogNameResolver.resolveField("browser", "브라우저 엔진", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("browser", null));
        assertThat(CatalogNameResolver.resolveField(null, "데이터베이스", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("database", null));
        assertThat(CatalogNameResolver.resolveField("other", "결제 시스템", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("other", "결제 시스템"));
    }

    @Test
    void proposesProductOnlyWhenNoProductHasThatName() {
        assertThat(CatalogNameResolver.resolveProduct("Apache Tomcat", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution("tomcat", null));
        assertThat(CatalogNameResolver.resolveProduct("Oracle Hyperion", SEED_CATALOG))
                .isEqualTo(new CatalogNameResolution(null, "Oracle Hyperion"));
        assertThat(CatalogNameResolver.resolveProduct(null, SEED_CATALOG).hasProposal()).isFalse();
    }

    @Test
    void normalizesNamesForComparison() {
        assertThat(CatalogNameNormalizer.normalize("악성 코드")).isEqualTo(CatalogNameNormalizer.normalize("악성코드"));
        assertThat(CatalogNameNormalizer.normalize("Node.js")).isEqualTo("nodejs");
        assertThat(CatalogNameNormalizer.normalize("정책·규제")).isEqualTo("정책규제");
        assertThat(CatalogNameNormalizer.normalize(null)).isEmpty();
    }

    @Test
    void appendsTermOnlyWhenMissing() {
        assertThat(CatalogTermMatcher.appendTerm("fortinet, fortios", "FortiGate")).isEqualTo("fortinet, fortios, FortiGate");
        assertThat(CatalogTermMatcher.appendTerm("fortinet, fortios", "FORTIOS")).isEqualTo("fortinet, fortios");
        assertThat(CatalogTermMatcher.appendTerm("", "악성코드")).isEqualTo("악성코드");
        // 쉼표는 낱말 구분자라 공백으로
        assertThat(CatalogTermMatcher.appendTerm("a", "b,c")).isEqualTo("a, b c");
    }
}
