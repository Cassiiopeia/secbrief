package kr.suhsaechan.secbrief.advisory.summary.quality;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import kr.suhsaechan.secbrief.advisory.fact.SourceFact;
import kr.suhsaechan.secbrief.advisory.fact.SourceFactLabel;

/**
 * 브리핑을 대조할 원문 쪽 값: 원문 제목, 번역 제목, 원문 글(요약 입력, 못 받았으면 null), 사실 값, CVE ID, CVSS 점수
 */
public record BriefQualitySource(String title, String translatedTitle, String sourceText, List<SourceFact> sourceFacts,
                                 String cveId, BigDecimal cvssScore) {

    public BriefQualitySource {
        sourceFacts = sourceFacts == null ? List.of() : List.copyOf(sourceFacts);
    }

    public boolean hasSourceText() {
        return sourceText != null && !sourceText.isBlank();
    }

    public BriefCheckScope toScope() {
        return hasSourceText() ? BriefCheckScope.FULL : BriefCheckScope.FACTS_ONLY;
    }

    /** 대조 글: 원문 제목 + 원문 글 + 사실 값 + CVE ID + CVSS 점수 (번역 제목은 AI 글이라 빼고, 빈 값 없이 줄로 이음) */
    String toGroundingText() {
        Stream<String> factValues = sourceFacts.stream().map(SourceFact::value);
        return Stream.concat(Stream.of(title, sourceText, cveId, cvssScore == null ? null : cvssScore.toPlainString()), factValues)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n"));
    }

    /** 알려진 CVSS 점수: 점수 열 > 사실 값 CVSS 점수 (없으면 빈 값) */
    Optional<BigDecimal> findKnownCvssScore() {
        if (cvssScore != null) {
            return Optional.of(cvssScore);
        }
        return sourceFacts.stream().filter(fact -> SourceFactLabel.CVSS_SCORE.equals(fact.label())).findFirst()
                .flatMap(fact -> toDecimal(fact.value()));
    }

    private static Optional<BigDecimal> toDecimal(String text) {
        try {
            return Optional.of(new BigDecimal(text.strip()));
        } catch (NumberFormatException exception) {
            return Optional.empty();
        }
    }
}
