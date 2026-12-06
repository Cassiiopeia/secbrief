package kr.suhsaechan.secbrief.application.notification;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.change.ArticleChange;
import kr.suhsaechan.secbrief.advisory.change.ArticleChangeKind;
import kr.suhsaechan.secbrief.advisory.change.ArticleValueChange;
import org.junit.jupiter.api.Test;

/**
 * CVE 변경 알림 글: 가장 중요한 변경 1개 + 외 N건, 값은 원문 그대로
 */
class CveChangeAlertMessagePolicyTest {

    private static final Instant DETECTED_AT = Instant.parse("2026-12-06T00:00:00Z");

    @Test
    void showsScoreChangeWithPreviousAndCurrentValues() {
        String body = CveChangeAlertMessagePolicy.toBody("CVE-2026-1111",
                List.of(change(ArticleChangeKind.CVSS_SCORE, "7.5", "9.8")));
        assertThat(body).isEqualTo("CVE-2026-1111 · CVSS 점수 7.5 → 9.8");
    }

    @Test
    void omitsPreviousValueWhenItWasMissing() {
        String body = CveChangeAlertMessagePolicy.toBody("CVE-2026-1111",
                List.of(change(ArticleChangeKind.SEVERITY, null, "심각")));
        assertThat(body).isEqualTo("CVE-2026-1111 · " + ArticleChangeKind.SEVERITY.label() + " 심각");
    }

    @Test
    void picksKevListingFirstAndCountsTheRest() {
        String body = CveChangeAlertMessagePolicy.toBody("CVE-2026-1111", List.of(
                change(ArticleChangeKind.CVSS_SCORE, "7.5", "9.8"),
                change(ArticleChangeKind.KEV_LISTED, null, null),
                change(ArticleChangeKind.DESCRIPTION, null, null)));
        assertThat(body).isEqualTo("CVE-2026-1111 · 악용 확인 등재 외 2건");
    }

    @Test
    void truncatesLongValuesAndHandlesNoChanges() {
        String longValue = "a".repeat(100);
        String body = CveChangeAlertMessagePolicy.toBody("CVE-2026-1111",
                List.of(change(ArticleChangeKind.AFFECTED_PRODUCT, null, longValue)));
        assertThat(body).endsWith("a".repeat(CveChangeAlertMessagePolicy.MAXIMUM_VALUE_LENGTH) + "…");
        assertThat(CveChangeAlertMessagePolicy.toBody("CVE-2026-1111", List.of())).isEqualTo("CVE-2026-1111");
    }

    private static ArticleChange change(ArticleChangeKind kind, String previousValue, String currentValue) {
        return ArticleChange.of(1L, new ArticleValueChange(kind, previousValue, currentValue), "NVD", null, false, DETECTED_AT);
    }
}
