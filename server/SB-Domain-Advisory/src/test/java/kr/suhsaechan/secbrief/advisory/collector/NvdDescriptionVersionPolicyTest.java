package kr.suhsaechan.secbrief.advisory.collector;

import static org.assertj.core.api.Assertions.assertThat;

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
        assertThat(NvdDescriptionVersionPolicy.findAffectedRange(description)).contains(expectedRange);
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
            "Supported versions that are affected are 12.2.1.4.0 and 14.1.2.0.0.",
            "This vulnerability was fixed in Firefox 161.",
            "A flaw was found in version 1.2.3 of the device."})
    void leavesAmbiguousDescriptionsAlone(String description) {
        assertThat(NvdDescriptionVersionPolicy.findAffectedRange(description)).isEmpty();
    }
}
