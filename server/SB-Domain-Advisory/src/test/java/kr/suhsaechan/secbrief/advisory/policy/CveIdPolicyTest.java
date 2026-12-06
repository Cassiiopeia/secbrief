package kr.suhsaechan.secbrief.advisory.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CVE ID 정규화: 대소문자·앞뒤 공백 허용 > 대문자, 연도 4자리·번호 4~7자리만, 글 속 일부·여러 개는 거절
 */
class CveIdPolicyTest {

    @Test
    void uppercasesAndStripsValidCveId() {
        assertThat(CveIdPolicy.normalize("  cve-2026-1234 ")).contains("CVE-2026-1234");
        assertThat(CveIdPolicy.normalize("CVE-2026-1234567")).contains("CVE-2026-1234567");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "CVE-26-1234", "CVE-2026-123", "CVE-2026-12345678", "CVE-2026-1234 CVE-2026-5678",
            "see CVE-2026-1234", "CVE-2026-1234x", "GHSA-xxxx-yyyy-zzzz"})
    void rejectsNonCveIdValues(String rawCveId) {
        assertThat(CveIdPolicy.normalize(rawCveId)).isEmpty();
    }
}
