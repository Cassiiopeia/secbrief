package kr.suhsaechan.secbrief.advisory.summary;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;
import org.junit.jupiter.api.Test;

/**
 * 영향 대상의 버전 경계 <-> 사실 값의 영향 버전: 상한 누락, 전체 버전 표현, 경계 낱말 뒤바뀜, 사실 값 기반 대체 글
 */
class AffectedVersionRangePolicyTest {

    private static final List<SourceFact> MONGOOSE = facts("mongoose (npm)", ">= 8.5.0, < 8.24.10",
            "mongoose (npm)", ">= 9.0.0, < 9.12.2");

    @Test
    void findsTextThatDropsTheUpperBound() {
        assertThat(isMismatched("Mongoose 8.5.0 이상 (해당 버전 범위 전체)", MONGOOSE)).isTrue();
        assertThat(isMismatched("Mongoose 8.5.0 이상", MONGOOSE)).isTrue();
        assertThat(isMismatched("Git LFS 1.3.0 이후 모든 버전", facts("git-lfs (Go)", ">= 1.3.0, <= 2.13.3"))).isTrue();
        assertThat(isMismatched("vue-i18n v9 이후", facts("vue-i18n (npm)", ">= 9.0.0, <= 11.4.13"))).isTrue();
        assertThat(isMismatched("Mongoose 전체 버전", MONGOOSE)).isTrue();
    }

    @Test
    void acceptsTextThatKeepsTheBounds() {
        assertThat(isMismatched("Mongoose 8.5.0 이상 8.24.10 미만", MONGOOSE)).isFalse();
        assertThat(isMismatched("Mongoose >= 9.0.0, < 9.12.2", MONGOOSE)).isFalse();
        assertThat(isMismatched("Mongoose 9.0.0~9.12.1", MONGOOSE)).isFalse();
        assertThat(isMismatched("Mongoose 9.x", MONGOOSE)).isFalse();
        assertThat(isMismatched("Mongoose", MONGOOSE)).isFalse();
    }

    @Test
    void acceptsLowerBoundOnlyWhenTheSourceRangeHasNoUpperBound() {
        List<SourceFact> mixed = facts("a (npm)", ">= 2.0.0", "b (npm)", "< 1.5.0");

        assertThat(isMismatched("a 2.0.0 이상", mixed)).isFalse();
        assertThat(isMismatched("a 2.0.0 이상", List.of())).isFalse();
    }

    @Test
    void findsSwappedBoundWords() {
        assertThat(isMismatched("Mongoose 8.24.10 이하", MONGOOSE)).isTrue();
        assertThat(isMismatched("Mongoose 8.5.0 초과 8.24.10 미만", MONGOOSE)).isTrue();
        assertThat(isMismatched("nltk 3.10.3 이하", facts("nltk (pip)", "<= 3.10.3"))).isFalse();
    }

    @Test
    void writesRangesOfTheMatchingPackageFromFacts() {
        assertThat(AffectedVersionRangePolicy.toRangeDetail("Mongoose", MONGOOSE))
                .isEqualTo("8.5.0 이상 8.24.10 미만, 9.0.0 이상 9.12.2 미만");
    }

    @Test
    void pointsToTheFactTableWhenRangesCannotBeAttributedOrAreTooLong() {
        List<SourceFact> twoPackages = facts("github.com/git-lfs/git-lfs (Go)", ">= 1.3.0, <= 2.13.3",
                "github.com/git-lfs/git-lfs/v3 (Go)", ">= 3.0.0, < 3.8.1");

        assertThat(AffectedVersionRangePolicy.toRangeDetail("Git LFS", twoPackages))
                .isEqualTo("버전 범위 2개, 사실 값 표 참고");
    }

    private static boolean isMismatched(String text, List<SourceFact> sourceFacts) {
        return AffectedVersionRangePolicy.findMismatchFragment(text, sourceFacts).isPresent();
    }

    // (패키지, 영향 버전) 짝 > 사실 값 목록
    private static List<SourceFact> facts(String... packageAndRangePairs) {
        List<SourceFact> sourceFacts = new ArrayList<>();
        for (int index = 0; index < packageAndRangePairs.length; index += 2) {
            sourceFacts.add(new SourceFact(SourceFactLabel.AFFECTED_PACKAGE, packageAndRangePairs[index]));
            sourceFacts.add(new SourceFact(SourceFactLabel.AFFECTED_VERSION, packageAndRangePairs[index + 1]));
        }
        return sourceFacts;
    }
}
