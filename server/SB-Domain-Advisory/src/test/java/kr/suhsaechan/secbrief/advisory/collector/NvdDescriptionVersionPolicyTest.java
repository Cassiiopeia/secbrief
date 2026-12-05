package kr.suhsaechan.secbrief.advisory.collector;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * NVD 설명의 영향 버전: 정형 표현만 뽑고 모호하면 뽑지 않음 (거절 사례는 실제 표본에서 틀리게 뽑히던 모양)
 */
class NvdDescriptionVersionPolicyTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "Example before 2.0.2 allows access. | < 2.0.2",
            "Prior to version 2.7.0, the endpoint is open. This issue has been patched in version 2.7.0. | < 2.7.0",
            "The plugin is vulnerable in all versions up to, and including, 1.2.1 via the hook. | <= 1.2.1",
            "This issue affects Example: from n/a through 2.11.3. | <= 2.11.3",
            "This issue affects AutoSys: from 12.1 through 24.0.01. | >= 12.1, <= 24.0.01",
            "Budibase from 3.41.0 before 4.0.0 contains a bypass. | >= 3.41.0, < 4.0.0",
            "In Eclipse MWE <= 2.27.0 a remote attacker can load classes. | <= 2.27.0",
            "In 3.11.1 and earlier, the loader trusts files. | <= 3.11.1",
            "FreeRDP before 3.33.0 contains an overflow in libfreerdp/codec/h264.c here. | < 3.33.0",
            "ToolJet before 3.21.94-beta contains a bypass. | < 3.21.94-beta"})
    void takesSingleStandardExpression(String description, String expectedRange) {
        assertThat(NvdDescriptionVersionPolicy.findAffectedRanges(description)).containsExactly(expectedRange);
    }

    @Test
    void takesOracleSupportedVersionList() {
        assertThat(NvdDescriptionVersionPolicy.findAffectedRanges("Vulnerability in the Oracle Text component.  "
                + "Supported versions that are affected are 19.3-19.32, 21.3-21.24 and  23.4.0-23.26.3. Easily exploitable "
                + "vulnerability. CVSS 3.1 Base Score 9.9."))
                .containsExactly(">= 19.3, <= 19.32", ">= 21.3, <= 21.24", ">= 23.4.0, <= 23.26.3");
        assertThat(NvdDescriptionVersionPolicy.findAffectedRanges(
                "The supported version that is affected is 12.2.1.4.0. Easily exploitable vulnerability."))
                .containsExactly("= 12.2.1.4.0");
    }

    @Test
    void takesRangeListOfOneProduct() {
        assertThat(NvdDescriptionVersionPolicy.findAffectedRanges("Improper Authentication in Apache Camel.  "
                + "This issue affects Apache Camel: from 4.0.0 before 4.18.6, from 4.19.0 before 4.22.3, from 4.23.0 before 4.24.0.  "
                + "Upgrade to Apache Camel 4.24.0. Users on the 4.22.x LTS release stream should upgrade to 4.22.3."))
                .containsExactly(">= 4.0.0, < 4.18.6", ">= 4.19.0, < 4.22.3", ">= 4.23.0, < 4.24.0");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "osTicket before 1.17.9 and 1.18.0 before 1.18.5 contains a flaw.",
            "In TeamCity before 2026.2, 2026.1.4, 2025.11.8 execution was possible.",
            "Example from version 2025 to before version 2026.3 writes files.",
            "N-central before 2026.4.1 HF3 uses a predictable credential.",
            "ToolJet before 3.21.96-LTS contains hard-coded credentials.",
            "OpenScape versions V11 R0.22 through V11 R2.11 and V10 R1.68 and earlier are affected.",
            "MailPlus Server before 4.0.0-21657 and 4.0.0-31657 allows attackers.",
            "AntiCsrf versions through 0.9.1 Beta on ASP.NET allows attackers.",
            "dotCMS through 26.11.03-01, and in the 25.07 LTS line, did not stop templates.",
            "Extension 1.0.0-6.9.8 does not validate the filter.",
            "All 2.x versions before 2.3.4 are affected.",
            "Supported versions that are affected are MySQL Server: 8.4.0-8.4.13, 9.7.0-9.7.4; MySQL Cluster: 8.0.0-8.0.50.",
            "This issue affects Drupal core versions: from 0.0.0 to 10.6.22, from 11.0.0 to 11.3.22.",
            "This issue affects Example: from 1.43.0 before 1.43.12, from 1.45.0 before 1.45.7, 1.47.",
            "This issue affects Tomcat: from 11.0.0 through 11.0.27, from 10.1.20 through 10.1.61. Version 8.5.100 is known to be affected.",
            "This issue affects OpenMeetings: from 4.0.0 before 9.2.0. OpenMeetings Docker: from 5.1.0 before 9.2.0.",
            "This vulnerability was fixed in Firefox 161.",
            "A flaw was found in version 1.2.3 of the device."})
    void leavesAmbiguousDescriptionsAlone(String description) {
        assertThat(NvdDescriptionVersionPolicy.findAffectedRanges(description)).isEmpty();
    }
}
