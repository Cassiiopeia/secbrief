package kr.suhsaechan.secbrief.advisory.policy;

import static kr.suhsaechan.secbrief.advisory.policy.SourceTextPolicy.toSourceText;
import static org.assertj.core.api.Assertions.assertThat;

import kr.suhsaechan.secbrief.advisory.constant.SourceCode;
import org.junit.jupiter.api.Test;

/**
 * 요약 입력 정리: HTML·코드 블록 제거, 문자 표기 풀기, 공백 정리, 6000자 제한, 쓸 만하지 않으면 null (40자 미만·제목에 들어 있는 글)
 * 수집 때 게시자 요약만 쓰는 출처는 800자 제한 (#192)
 */
class SourceTextPolicyTest {

    private static final String TITLE = "Example VPN flaw exploited";

    @Test
    void stripsTagsScriptsAndEntities() {
        String rawSourceText = """
                <style>p { color: red; }</style><p>Example&nbsp;Corp says &quot;no customer data&quot; was taken.</p>
                <script>alert('x')</script><p>The flaw affects versions &lt; 2.4.1 &#8212; patch now.</p>
                """;

        assertThat(toSourceText(rawSourceText, TITLE)).isEqualTo(
                "Example Corp says \"no customer data\" was taken. The flaw affects versions < 2.4.1 — patch now.");
    }

    @Test
    void keepsSentencesApartWhenTagsAreRemoved() {
        String rawSourceText = "<p>First sentence about the incident at Example Corp.</p><p>Second sentence here.</p>";

        assertThat(toSourceText(rawSourceText, TITLE))
                .isEqualTo("First sentence about the incident at Example Corp. Second sentence here.");
    }

    @Test
    void truncatesToMaximumLengthWithoutSplittingSurrogatePair() {
        String longText = "가".repeat(SourceTextPolicy.MAXIMUM_SOURCE_TEXT_LENGTH - 1) + "😀" + "나".repeat(10);

        String sourceText = toSourceText(longText, TITLE);

        assertThat(sourceText).hasSize(SourceTextPolicy.MAXIMUM_SOURCE_TEXT_LENGTH - 1).endsWith("가");
    }

    @Test
    void returnsNullForMissingShortOrTitleOnlyText() {
        assertThat(toSourceText(null, TITLE)).isNull();
        assertThat(toSourceText("   <br/> ", TITLE)).isNull();
        assertThat(toSourceText("a".repeat(SourceTextPolicy.MINIMUM_SOURCE_TEXT_LENGTH - 1), TITLE)).isNull();
        assertThat(toSourceText("a".repeat(SourceTextPolicy.MINIMUM_SOURCE_TEXT_LENGTH), TITLE)).isNotNull();
        // 제목에 통째로 들어 있는 글 (대소문자 무시)
        String title = "CVE-2026-0002: Example Library 4.0 deserialization flaw in the parser.";
        assertThat(toSourceText("example library 4.0 DESERIALIZATION flaw in the parser.", title)).isNull();
    }

    @Test
    void returnsNullWhenTextIsOnlyWebAddresses() {
        // Debian 권고 피드: 요약문 자리에 추적 페이지 주소만 있음 (요약할 사실 없음)
        assertThat(toSourceText("https://security-tracker.example.test/tracker/EXSA-0000-1-security-update", TITLE)).isNull();
        assertThat(toSourceText("See https://example.test/advisories/a-very-long-advisory-path-0001 for details", TITLE)).isNull();
        String textWithAddress = "Example Corp fixed an authentication bypass in the admin console. https://example.test/advisory";
        assertThat(toSourceText(textWithAddress, TITLE)).isEqualTo(textWithAddress);
    }

    @Test
    void isWorthSummarizingChecksStoredTextBeforeSummarizing() {
        assertThat(SourceTextPolicy.isWorthSummarizing(null, TITLE)).isFalse();
        assertThat(SourceTextPolicy.isWorthSummarizing("https://security-tracker.example.test/tracker/EXSA-0000-1", TITLE)).isFalse();
        assertThat(SourceTextPolicy.isWorthSummarizing(
                "Attackers are exploiting a flaw in Example VPN to steal session tokens.", TITLE)).isTrue();
    }

    @Test
    void cutsCollectedTextToPublisherSummaryLengthOnlyForSummaryOnlySources() {
        // 요약문 칸에 본문 전체를 주는 피드 (CSO Online 형식)
        String fullBodyInSummary = "<p>" + "Example Corp patched a gateway flaw. ".repeat(100) + "</p>";

        String summaryOnlyText = SourceTextPolicy.toCollectedSourceText(fullBodyInSummary, TITLE, SourceCode.CSO_ONLINE);
        String otherSourceText = SourceTextPolicy.toCollectedSourceText(fullBodyInSummary, TITLE, SourceCode.BLEEPING_COMPUTER);

        assertThat(summaryOnlyText).hasSizeLessThanOrEqualTo(SourceTextPolicy.MAXIMUM_PUBLISHER_SUMMARY_LENGTH)
                .startsWith("Example Corp patched a gateway flaw.");
        assertThat(otherSourceText).hasSizeGreaterThan(SourceTextPolicy.MAXIMUM_PUBLISHER_SUMMARY_LENGTH);
        assertThat(SourceTextPolicy.toCollectedSourceText("짧은 요약", TITLE, SourceCode.BOANNEWS)).isNull();
        assertThat(SourceTextPolicy.isPublisherSummaryOnly(null)).isFalse();
    }
}
