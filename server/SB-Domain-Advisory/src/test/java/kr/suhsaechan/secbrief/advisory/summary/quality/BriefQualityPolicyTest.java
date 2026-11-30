package kr.suhsaechan.secbrief.advisory.summary.quality;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import kr.suhsaechan.secbrief.advisory.summary.AffectedTarget;
import kr.suhsaechan.secbrief.advisory.summary.ArticleBrief;
import org.junit.jupiter.api.Test;

/**
 * 브리핑 품질 점검 (#164): 원문에 없는 버전·숫자·CVE·제품, 다른 CVSS 점수, 번역 이상, 너무 짧음, 일반 문구
 * 원문 글이 없으면 원문 글이 필요한 사유는 보지 않음, 원문과 맞는 브리핑은 의심 없음
 * 버전 낱말은 낱말째 근거 1개, 같은 값은 필드가 여러 개여도 1건 (#184)
 */
class BriefQualityPolicyTest {

    private static final String TITLE = "Example Router 4.8 flaw exploited";
    private static final String SOURCE_TEXT = "CVE-2026-1001 lets attackers run code on Example Router before 4.8.2. "
            + "Fixed in 4.8.2. Rated CVSS 9.8 by the vendor.";
    private static final String WHAT_HAPPENED = "Example Router 4.8.2 이전 버전에서 원격 코드 실행 취약점 CVE-2026-1001 이 악용되고 있어요.";

    @Test
    void groundedBriefHasNoSuspicion() {
        BriefQualityReport report = BriefQualityPolicy.inspect(brief(WHAT_HAPPENED, "4.8.2 미만"), source(SOURCE_TEXT, null));

        assertThat(report.scope()).isEqualTo(BriefCheckScope.FULL);
        assertThat(report.isSuspicious()).isFalse();
    }

    @Test
    void flagsVersionCveAndProductNotInSource() {
        ArticleBrief brief = new ArticleBrief("Example Router 취약점이 악용되고 있어요.",
                "Example Router 4.9.1 에서 CVE-2026-2002 취약점이 악용되고 있어요. 피해 기관은 12곳이에요.", null,
                List.of(new AffectedTarget("Other Switch", "4.9.1 미만")), List.of("4.8.2 로 올리세요."));

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, source(SOURCE_TEXT, null));

        assertThat(report.suspicions()).extracting(BriefSuspicion::kind).contains(BriefSuspicionKind.VERSION_NOT_IN_SOURCE,
                BriefSuspicionKind.CVE_NOT_IN_SOURCE, BriefSuspicionKind.NUMBER_NOT_IN_SOURCE,
                BriefSuspicionKind.PRODUCT_NOT_IN_SOURCE);
        assertThat(report.suspicions()).extracting(BriefSuspicion::toSampleText)
                .contains("[버전] 무슨 일·영향 대상 조건 「4.9.1」 · 원문·사실 값에 없음", "[CVE 번호] 무슨 일 「CVE-2026-2002」 · 원문·사실 값에 없음",
                        "[숫자] 무슨 일 「12」 · 원문·사실 값에 없음", "[제품] 영향 대상 「Other Switch」 · 원문에 이 이름이 없음");
        assertThat(report.toKindCodes()).isEqualTo("CVE_NOT_IN_SOURCE,VERSION_NOT_IN_SOURCE,NUMBER_NOT_IN_SOURCE,PRODUCT_NOT_IN_SOURCE");
    }

    @Test
    void flagsCvssScoreDifferentFromFactEvenWithoutSourceText() {
        ArticleBrief brief = brief("Example Router 원격 코드 실행 취약점이 CVSS 7.5점으로 평가됐어요. 패치가 나왔어요.", null);

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, source(null, new BigDecimal("9.8")));

        assertThat(report.scope()).isEqualTo(BriefCheckScope.FACTS_ONLY);
        assertThat(report.suspicions()).singleElement().satisfies(suspicion -> {
            assertThat(suspicion.kind()).isEqualTo(BriefSuspicionKind.CVSS_MISMATCH);
            assertThat(suspicion.toSampleText()).isEqualTo("[CVSS 점수] 무슨 일 「7.5」 · 사실 값 CVSS 점수 9.8");
        });
    }

    @Test
    void cvssVersionAndSameScoreAreNotMismatch() {
        ArticleBrief brief = brief("Example Router 원격 코드 실행 취약점이 CVSS 3.1 기준 9.8점이에요. 패치가 나왔어요.", null);

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, new BriefQualitySource(TITLE, null, null,
                List.of(new SourceFact(SourceFactLabel.CVSS_SCORE, "9.8")), null, null));

        assertThat(report.isSuspicious()).isFalse();
    }

    @Test
    void sourceTextRuleIsSkippedWithoutSourceText() {
        ArticleBrief brief = brief("Example Router 4.9.1 에서 CVE-2026-2002 취약점이 악용되고 있어요.", "4.9.1 미만");

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, source(null, null));

        assertThat(report.isSuspicious()).isFalse();
    }

    @Test
    void flagsForeignScriptNotInSource() {
        ArticleBrief brief = brief("Example Router 社가 범위 外 쓰기 취약점을 고친 버전 4.8.2 를 냈어요.", null);

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, source(SOURCE_TEXT, null));

        assertThat(report.suspicions()).extracting(BriefSuspicion::kind).containsExactly(BriefSuspicionKind.FOREIGN_SCRIPT);
        assertThat(report.suspicions().get(0).value()).isEqualTo("社外");
    }

    @Test
    void flagsTooShortAndGenericBrief() {
        ArticleBrief brief = new ArticleBrief("보안 수칙을 지켜야 해요.", "경계 조건을 잘못 처리했어요.", null, List.of(), List.of());

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, source(null, null));

        assertThat(report.suspicions()).extracting(BriefSuspicion::kind)
                .containsExactly(BriefSuspicionKind.TOO_SHORT, BriefSuspicionKind.GENERIC);
    }

    @Test
    void packageVersionWordIsOneVersionSuspicionAcrossFields() {
        // DSA-6637-1 needrestart: 3.11-1.1~deb13u2 가 무슨 일·영향 대상 조건·대응 3곳 (원문은 deb13u1)
        ArticleBrief brief = new ArticleBrief("needrestart 취약점을 고친 수정판이 나왔어요.",
                "needrestart 수정판 3.11-1.1~deb13u2 가 나왔어요. 바로 올리세요.", null,
                List.of(new AffectedTarget("needrestart", "3.11-1.1~deb13u2 미만")), List.of("3.11-1.1~deb13u2 로 올리세요."));
        BriefQualitySource source = new BriefQualitySource("DSA-6637-1 needrestart - security update", null,
                "needrestart is vulnerable. Fixed in version 3.11-1.1~deb13u1.", List.of(), null, null);

        BriefQualityReport report = BriefQualityPolicy.inspect(brief, source);

        assertThat(report.suspicions()).extracting(BriefSuspicion::kind)
                .doesNotContain(BriefSuspicionKind.NUMBER_NOT_IN_SOURCE);
        assertThat(report.suspicions()).extracting(BriefSuspicion::toSampleText)
                .containsExactly("[버전] 무슨 일·영향 대상 조건·대응 「3.11-1.1~deb13u2」 · 원문·사실 값에 없음");
    }

    @Test
    void groundedPackageVersionWordHasNoSuspicion() {
        BriefQualityReport report = BriefQualityPolicy.inspect(brief("Example Router 수정판은 4.8.2-1~deb13u1 이에요. 바로 올리세요.", null),
                source(SOURCE_TEXT + " Package 4.8.2-1~deb13u1.", null));

        assertThat(report.isSuspicious()).isFalse();
    }

    @Test
    void numberInsideWordWithoutDottedNumberShowsContainingWord() {
        BriefQualityReport report = BriefQualityPolicy.inspect(brief("Example Router 수정판은 deb13u2 꾸러미예요. 바로 올리세요.", null),
                source(SOURCE_TEXT + " Package deb13u1.", null));

        assertThat(report.suspicions()).extracting(BriefSuspicion::toSampleText)
                .containsExactly("[숫자] 무슨 일 「2」 · 「deb13u2」 속 값, 원문·사실 값에 없음");
    }

    @Test
    void evidenceKeyIsStableAndFitsColumn() {
        BriefSuspicion suspicion = new BriefSuspicion(BriefSuspicionKind.VERSION_NOT_IN_SOURCE, "무슨 일", "4.9.1", null);

        assertThat(suspicion.toEvidenceKey()).isEqualTo(new BriefSuspicion(BriefSuspicionKind.VERSION_NOT_IN_SOURCE, "무슨 일",
                "4.9.1", null).toEvidenceKey()).startsWith("VERSION_NOT_IN_SOURCE:").hasSizeLessThanOrEqualTo(64);
        // 필드가 달라도 같은 값이면 같은 근거
        assertThat(new BriefSuspicion(BriefSuspicionKind.VERSION_NOT_IN_SOURCE, "무슨 일·대응", "4.9.1", null).toEvidenceKey())
                .isEqualTo(suspicion.toEvidenceKey());
    }

    private static ArticleBrief brief(String whatHappened, String affectedDetail) {
        return new ArticleBrief("Example Router 취약점이 악용되고 있어요.", whatHappened, null,
                affectedDetail == null ? List.of() : List.of(new AffectedTarget("Example Router", affectedDetail)),
                List.of("4.8.2 이상으로 올리세요."));
    }

    private static BriefQualitySource source(String sourceText, BigDecimal cvssScore) {
        return new BriefQualitySource(TITLE, "Example Router 4.8 결함 악용", sourceText, List.of(), null, cvssScore);
    }
}
