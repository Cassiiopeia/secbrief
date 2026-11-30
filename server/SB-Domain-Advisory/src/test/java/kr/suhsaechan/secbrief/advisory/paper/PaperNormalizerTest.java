package kr.suhsaechan.secbrief.advisory.paper;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.collector.CollectedPaper;
import org.junit.jupiter.api.Test;

/**
 * 받은 논문 > 저장 초안: 필수값(식별자·제목·http(s) 링크), 저자 표시, 게시일 대체, DOI 소문자, 짧은 초록 버림
 */
class PaperNormalizerTest {

    private static final Instant COLLECTED_AT = Instant.parse("2026-11-30T03:00:00Z");
    private static final String INVENTED_ABSTRACT = "A made-up study of an imaginary protocol that nobody has written about, "
            + "used only as test input for the normalizer.";

    @Test
    void buildsDraftWithAuthorDisplayAndLowercaseDoi() {
        PaperDraft draft = PaperNormalizer.normalize(collected("  Invented   Title ", "https://doi.org/10.1/X",
                List.of("A Kim", "B Lee", "C Park", "D Choi", "E Jung"), "10.1000/ABC", null, INVENTED_ABSTRACT),
                COLLECTED_AT).orElseThrow();

        assertThat(draft.title()).isEqualTo("Invented Title");
        assertThat(draft.authorNames()).isEqualTo("A Kim, B Lee, C Park 외 2명");
        assertThat(draft.authorCount()).isEqualTo(5);
        assertThat(draft.doi()).isEqualTo("10.1000/abc");
        assertThat(draft.titleKey()).isEqualTo(PaperTitleKey.of("invented title"));
        assertThat(draft.publishedAt()).isEqualTo(COLLECTED_AT);
        assertThat(draft.isPublishedAtEstimated()).isTrue();
        assertThat(draft.abstractHash()).hasSize(64);
    }

    @Test
    void decodesLatexAccentsInTitleAndAuthorNames() {
        PaperDraft draft = PaperNormalizer.normalize(collected("Erd\\H{o}s Graphs in G\\\"odel Proofs", "https://arxiv.org/abs/2611.00001",
                List.of("Felix D\\\"orre", "Jo\\~ao R. Campos", "Milan \\v{S}alko"), null, null, null),
                COLLECTED_AT).orElseThrow();

        assertThat(draft.title()).isEqualTo("Erdős Graphs in Gödel Proofs");
        assertThat(draft.titleKey()).isEqualTo(PaperTitleKey.of("Erdős Graphs in Gödel Proofs"));
        assertThat(draft.authorNames()).isEqualTo("Felix Dörre, João R. Campos, Milan Šalko");
    }

    @Test
    void rejectsMissingTitleOrNonWebLandingUrl() {
        assertThat(PaperNormalizer.normalize(collected(" ", "https://example.org/p", List.of(), null, null, null),
                COLLECTED_AT)).isEmpty();
        assertThat(PaperNormalizer.normalize(collected("Title", "ftp://example.org/p", List.of(), null, null, null),
                COLLECTED_AT)).isEmpty();
        assertThat(PaperNormalizer.normalize(collected("Title", "javascript:alert(1)", List.of(), null, null, null),
                COLLECTED_AT)).isEmpty();
    }

    @Test
    void dropsTooShortAbstractAndNonDoiValueAndKeepsPastPublishedAt() {
        Instant publishedAt = Instant.parse("2026-11-28T00:00:00Z");

        PaperDraft draft = PaperNormalizer.normalize(collected("Title", "https://example.org/p", List.of(), "not-a-doi",
                publishedAt, "too short"), COLLECTED_AT).orElseThrow();

        assertThat(draft.hasAbstract()).isFalse();
        assertThat(draft.abstractHash()).isNull();
        assertThat(draft.doi()).isNull();
        assertThat(draft.publishedAt()).isEqualTo(publishedAt);
        assertThat(draft.isPublishedAtEstimated()).isFalse();
        assertThat(draft.authorNames()).isEmpty();
    }

    private static CollectedPaper collected(String title, String landingUrl, List<String> authorNames, String doi,
                                            Instant publishedAt, String abstractText) {
        return new CollectedPaper("external-1", doi, title, authorNames, "Invented Venue", publishedAt, landingUrl, null,
                abstractText, false, false, List.of());
    }
}
