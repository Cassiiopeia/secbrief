package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Crossref works 파싱: 필드 매핑, JATS 초록 평문, 학회 이름 낱말 거름, DOI 확인, 엔티티 해석, 다음 커서
 */
class CrossrefWorksParserTest {

    private static final List<String> CCS_WORDS = CrossrefWorksParser.toRequiredVenueWords(
            "ACM SIGSAC Conference on Computer and Communications Security");

    @Test
    void buildsVenueWordsIgnoringShortWords() {
        assertThat(CCS_WORDS).containsExactly("acm", "sigsac", "conference", "computer", "and", "communications", "security");
        assertThat(CrossrefWorksParser.toRequiredVenueWords(null)).isEmpty();
    }

    @Test
    void mapsFieldsAndCleansJatsAbstract() {
        CrossrefWorksPage page = CrossrefWorksParser.parse(readFixture("crossref-works.json"), CCS_WORDS);

        assertThat(page.papers()).hasSize(1);
        CollectedPaper paper = page.papers().getFirst();
        assertThat(paper.externalId()).isEqualTo("10.9999/invented.1");
        assertThat(paper.doi()).isEqualTo("10.9999/invented.1");
        assertThat(paper.title()).isEqualTo("An Imaginary Audit & Review");
        assertThat(paper.authorNames()).containsExactly("Hana Testkim", "Solo");
        assertThat(paper.venueName()).startsWith("Proceedings of the 2026 ACM SIGSAC");
        assertThat(paper.publishedAt()).isEqualTo(Instant.parse("2026-11-01T00:00:00Z"));
        assertThat(paper.abstractText()).isEqualTo("First invented paragraph. Second made-up paragraph.");
        assertThat(paper.contentLicenseUrl()).isEqualTo("https://example.org/license/vor");
        assertThat(paper.landingUrl()).isEqualTo("https://doi.org/10.9999/invented.1");
        assertThat(paper.isAbstractRetained()).isFalse();
        assertThat(paper.isPreprint()).isFalse();
        assertThat(page.receivedItemCount()).isEqualTo(4);
    }

    @Test
    void keepsAllValidDoisWithoutVenueWordsAndUnescapesVenue() {
        CrossrefWorksPage page = CrossrefWorksParser.parse(readFixture("crossref-works.json"), List.of());

        assertThat(page.papers()).extracting(CollectedPaper::externalId)
                .containsExactly("10.9999/invented.1", "10.9999/invented.2", "10.9999/invented.3");
        CollectedPaper entityVenuePaper = page.papers().get(2);
        assertThat(entityVenuePaper.venueName()).isEqualTo("IEEE Transactions on Fake & Invented Security");
        // published 없으면 created
        assertThat(entityVenuePaper.publishedAt()).isEqualTo(Instant.parse("2026-09-05T00:00:00Z"));
        assertThat(entityVenuePaper.abstractText()).isNull();
        // 라이선스 여러 개면 Creative Commons 먼저
        assertThat(entityVenuePaper.contentLicenseUrl()).isEqualTo("https://creativecommons.org/licenses/by-nc/4.0/");
    }
}
