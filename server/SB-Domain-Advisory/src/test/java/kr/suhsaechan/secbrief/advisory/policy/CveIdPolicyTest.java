package kr.suhsaechan.secbrief.advisory.policy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * CVE 번호 정리: 대문자·공백 정리, 번호 4~7자리만
 */
class CveIdPolicyTest {

    @Test
    void normalizesCaseAndWhitespace() {
        assertThat(CveIdPolicy.normalize("  cve-2026-12345 ")).contains("CVE-2026-12345");
        assertThat(CveIdPolicy.normalize("CVE-2021-1234567")).contains("CVE-2021-1234567");
    }

    @Test
    void rejectsMalformedIds() {
        assertThat(CveIdPolicy.normalize(null)).isEmpty();
        assertThat(CveIdPolicy.normalize("")).isEmpty();
        assertThat(CveIdPolicy.normalize("CVE-2026-123")).isEmpty();
        assertThat(CveIdPolicy.normalize("CVE-2026-12345678")).isEmpty();
        assertThat(CveIdPolicy.normalize("CVE-26-12345")).isEmpty();
        assertThat(CveIdPolicy.normalize("log4shell")).isEmpty();
        assertThat(CveIdPolicy.normalize("CVE-2026-12345 extra")).isEmpty();
    }
}
