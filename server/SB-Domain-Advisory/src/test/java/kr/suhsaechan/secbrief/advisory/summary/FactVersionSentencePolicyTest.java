package kr.suhsaechan.secbrief.advisory.summary;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 버전 문장은 사실 값에서: 이름 맞추기, AI 의 버전 조건 버리기, 조치 버전 대응, 새 요약의 버전 숫자 거부
 */
class FactVersionSentencePolicyTest {

    private static final List<SourceFact> GHSA_FACTS = List.of(
            fact(SourceFactLabel.AFFECTED_PACKAGE, "mongoose (npm)"), fact(SourceFactLabel.AFFECTED_VERSION, ">= 8.5.0, < 8.24.10"),
            fact(SourceFactLabel.PATCHED_VERSION, "8.24.10"));

    @Test
    void replacesAiRangeWithFactRangeAndPatchedAction() {
        ArticleBrief brief = brief(List.of(new AffectedTarget("Mongoose", "8.5.0 이상")),
                List.of("8.24.10으로 올리세요.", "입력을 검증하세요."));

        ArticleBrief display = FactVersionSentencePolicy.toDisplayBrief(brief, GHSA_FACTS);

        assertThat(display.affected()).containsExactly(new AffectedTarget("Mongoose", "8.5.0 이상 8.24.10 미만"));
        assertThat(display.actions()).containsExactly("mongoose: 8.24.10 버전으로 올리세요.", "입력을 검증하세요.");
    }

    @Test
    void keepsWrittenConditionAndPointsToSourceWhenThereIsNone() {
        List<SourceFact> facts = List.of(fact(SourceFactLabel.SEVERITY, "CRITICAL"));
        ArticleBrief brief = brief(List.of(new AffectedTarget("Example Hub", "관리 API를 외부에 연 경우"),
                new AffectedTarget("Example VPN", "11.2.26.0.000 버전"), new AffectedTarget("Example Gateway", null)), List.of());

        assertThat(FactVersionSentencePolicy.toDisplayBrief(brief, facts).affected())
                .extracting(AffectedTarget::target, AffectedTarget::detail)
                .containsExactly(tuple("Example Hub", "관리 API를 외부에 연 경우"),
                        tuple("Example VPN", "11.2.26.0.000 버전"),
                        tuple("Example Gateway", FactVersionSentencePolicy.CHECK_SOURCE_DETAIL));
    }

    @Test
    void matchesCpeProductWithoutVendorAndKeepsPlatformNameApart() {
        List<SourceFact> cpeFacts = List.of(fact(SourceFactLabel.AFFECTED_VERSION_RANGE, "fortinet fortios: < 7.0.5"),
                fact(SourceFactLabel.AFFECTED_VERSION_RANGE, "fortinet fortiproxy: <= 7.2.1"));
        ArticleBrief brief = brief(List.of(new AffectedTarget("FortiOS", null), new AffectedTarget("FortiProxy", null)), List.of());

        assertThat(FactVersionSentencePolicy.toDisplayBrief(brief, cpeFacts).affected())
                .extracting(AffectedTarget::detail).containsExactly("7.0.5 미만", "7.2.1 이하");

        List<SourceFact> describedFacts = List.of(fact(SourceFactLabel.AFFECTED_VERSION_RANGE, "<= 1.2.1"));
        assertThat(FactVersionSentencePolicy.toDisplayBrief(
                brief(List.of(new AffectedTarget("Example Addons", null)), List.of()), describedFacts).affected())
                .extracting(AffectedTarget::detail).containsExactly("1.2.1 이하");
        assertThat(FactVersionSentencePolicy.toDisplayBrief(
                brief(List.of(new AffectedTarget("WordPress", null)), List.of()), describedFacts).affected())
                .extracting(AffectedTarget::detail).containsExactly(FactVersionSentencePolicy.CHECK_SOURCE_DETAIL);
    }

    @Test
    void leavesBriefOfSourceWithoutFactsAsWritten() {
        ArticleBrief brief = brief(List.of(new AffectedTarget("Example", "2.4.1 이전 버전")), List.of("2.4.1로 올리세요."));

        assertThat(FactVersionSentencePolicy.toDisplayBrief(brief, List.of())).isEqualTo(brief);
    }

    @ParameterizedTest
    @ValueSource(strings = {"2.4.1로 올리세요.", "Example 7.3 이전 버전에 결함이 있어요.", "버전 12.1에서 생겨요.",
            "12.2.1.4.0을 쓰는 경우", "Firefox 161로 업데이트하세요.", "2.x 계열이 해당돼요."})
    void findsVersionNumbers(String text) {
        assertThat(VersionClaimPolicy.hasVersionNumber(text)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"HTTP/1.1 요청을 보내면 악용돼요.", "127.0.0.1에서만 열려요.", "10월 28일까지 조치하세요.",
            "플러그인 6종이 영향을 받아요.", "TLS 1.3 연결에서 생겨요.", "$1.5 million 이상 피해가 났어요."})
    void leavesOtherNumbers(String text) {
        assertThat(VersionClaimPolicy.hasVersionNumber(text)).isFalse();
    }

    @Test
    void rejectsVersionNumbersInNewBriefOfFactSource() {
        ArticleBrief draft = new ArticleBrief("mongoose에서 필터를 우회할 수 있어요.", "mongoose의 필터 설정에 우회 결함이 있어요.", null,
                List.of(new AffectedTarget("mongoose", "8.5.0 이상")), List.of("8.24.10으로 올리세요."));

        ArticleSummaryValidation validation = ArticleSummaryPolicy.validate("mongoose filter bypass",
                "mongoose >= 8.5.0, < 8.24.10 allows bypass. Fixed in 8.24.10.", GHSA_FACTS, draft);

        assertThat(validation.isAccepted()).isTrue();
        assertThat(validation.acceptedBrief().affected()).containsExactly(new AffectedTarget("mongoose", null));
        assertThat(validation.acceptedBrief().actions()).isEmpty();
        assertThat(validation.problems()).extracting(SummaryProblem::reason)
                .containsOnly(ArticleSummaryPolicy.REASON_HAS_VERSION);
    }

    @Test
    void keepsGroundedVersionsInNewBriefWhenFactsHaveNoRange() {
        ArticleBrief draft = new ArticleBrief("Example VPN에서 인증을 건너뛸 수 있어요.", "Example VPN의 로그인 확인에 결함이 있어요.", null,
                List.of(new AffectedTarget("Example VPN", "2.4.1 이전 버전")), List.of());

        ArticleSummaryValidation validation = ArticleSummaryPolicy.validate("Example VPN bypass",
                "Example VPN before 2.4.1 allows bypass.", List.of(fact(SourceFactLabel.SEVERITY, "CRITICAL")), draft);

        assertThat(validation.acceptedBrief().affected()).containsExactly(new AffectedTarget("Example VPN", "2.4.1 이전 버전"));
    }

    private static ArticleBrief brief(List<AffectedTarget> affected, List<String> actions) {
        return new ArticleBrief("한 줄 결론이에요.", "무슨 일인지 알려요.", null, affected, actions);
    }

    private static SourceFact fact(String label, String value) {
        return new SourceFact(label, value);
    }
}
