package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * arXiv RSS 파싱: 새 글·교차 게재만, 판 번호 뺀 ID, 초록 앞머리 제거, 저자 나누기, 라이선스
 */
class ArxivRssParserTest {

    private final List<CollectedPaper> papers = ArxivRssParser.parse(readFixture("arxiv-rss.xml"));

    @Test
    void keepsOnlyNewAndCrossAnnouncementsWithValidLink() {
        assertThat(papers).extracting(CollectedPaper::externalId).containsExactly("2611.90001", "2611.90002");
    }

    @Test
    void mapsFields() {
        CollectedPaper paper = papers.getFirst();
        assertThat(paper.title()).isEqualTo("Invented Lattice Probe for Test Fixtures");
        assertThat(paper.landingUrl()).isEqualTo("https://arxiv.org/abs/2611.90001");
        assertThat(paper.authorNames()).containsExactly("Alice Example", "Bob Sample", "Carol Placeholder");
        assertThat(paper.subjectHints()).containsExactly("cs.CR", "cs.LG");
        assertThat(paper.publishedAt()).isEqualTo(Instant.parse("2026-11-30T05:00:00Z"));
        assertThat(paper.contentLicenseUrl()).isEqualTo("http://creativecommons.org/licenses/by/4.0/");
        assertThat(paper.venueName()).isEqualTo(ArxivRssParser.VENUE_NAME);
        assertThat(paper.doi()).isNull();
        assertThat(paper.isAbstractRetained()).isTrue();
        assertThat(paper.isPreprint()).isTrue();
    }

    @Test
    void stripsAnnouncementPrefixAndMarkupButKeepsMath() {
        assertThat(papers.getFirst().abstractText())
                .isEqualTo("This made-up abstract describes an imaginary probe. It has a second line with a tag and math $a<b$.");
        assertThat(papers.get(1).abstractText()).isEqualTo("가상의 공격 기법을 다룬 시험용 초록");
        assertThat(papers.get(1).contentLicenseUrl()).isNull();
    }
}
