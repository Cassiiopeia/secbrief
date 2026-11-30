package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.paper.PaperTitleKey;
import org.junit.jupiter.api.Test;

/**
 * 학회 페이지 파싱 (USENIX, IEEE S&P, NDSS 목록·논문 페이지) + 연도 주소 틀 펼치기
 */
class ConferencePageParsersTest {

    @Test
    void expandsFourAndTwoDigitYearsForCurrentAndNextSeoulYear() {
        // 서울은 이미 2027-01-01
        Instant now = Instant.parse("2026-12-31T16:00:00Z");

        assertThat(ConferenceYearUrls.expand("https://sp{yyyy}.example.test/usenixsecurity{yy}", now))
                .containsExactly(new ConferenceYearUrl(2027, "https://sp2027.example.test/usenixsecurity27"),
                        new ConferenceYearUrl(2028, "https://sp2028.example.test/usenixsecurity28"));
        assertThat(ConferenceYearUrls.expand("https://fixed.example.test/list", now))
                .containsExactly(new ConferenceYearUrl(2027, "https://fixed.example.test/list"));
    }

    @Test
    void parsesUsenixSessions() {
        ConferenceYearUrl yearUrl = new ConferenceYearUrl(2026,
                "https://www.usenix.org/conference/usenixsecurity26/technical-sessions");

        List<CollectedPaper> papers = UsenixSessionsParser.parse(readFixture("usenix-sessions.html"), yearUrl);

        // 같은 발표가 두 세션에 있으면 그대로 두 번 (수집기가 식별자로 합침), 제목 없는 칸은 버림
        assertThat(papers).hasSize(2);
        CollectedPaper paper = papers.getFirst();
        assertThat(paper.externalId()).isEqualTo("usenixsecurity26/example-alice");
        assertThat(paper.title()).isEqualTo("Imaginary Fuzzing of Pretend Firmware");
        assertThat(paper.landingUrl()).isEqualTo("https://www.usenix.org/conference/usenixsecurity26/presentation/example-alice");
        assertThat(paper.authorNames()).containsExactly("Alice Example", "Bob Sample", "Carol Placeholder");
        assertThat(paper.abstractText()).isEqualTo("First made-up paragraph. Second made-up paragraph × 2.");
        assertThat(paper.venueName()).isEqualTo("USENIX Security 2026");
        assertThat(paper.publishedAt()).isNull();
        assertThat(paper.isAbstractRetained()).isFalse();
        assertThat(paper.isPreprint()).isFalse();
    }

    @Test
    void parsesIeeeSpAcceptedPapers() {
        ConferenceYearUrl yearUrl = new ConferenceYearUrl(2026, "https://sp2026.ieee-security.org/accepted-papers.html");

        List<CollectedPaper> papers = IeeeSpAcceptedPapersParser.parse(readFixture("ieee-sp-accepted.html"), yearUrl);

        assertThat(papers).hasSize(1);
        CollectedPaper paper = papers.getFirst();
        assertThat(paper.title()).isEqualTo("Pretend Side Channel in Invented Chips");
        assertThat(paper.externalId()).isEqualTo(PaperTitleKey.of("Pretend Side Channel in Invented Chips"));
        assertThat(paper.authorNames()).containsExactly("Ivy Madeup", "Jack Notreal");
        assertThat(paper.landingUrl()).isEqualTo(yearUrl.url());
        assertThat(paper.abstractText()).isNull();
        assertThat(paper.venueName()).isEqualTo("IEEE S&P 2026");
    }

    @Test
    void parsesNdssListWithSlugAndAuthorsWithoutAffiliations() {
        ConferenceYearUrl yearUrl = new ConferenceYearUrl(2026, "https://www.ndss-symposium.org/ndss2026/accepted-papers/");

        List<CollectedPaper> papers = NdssAcceptedPapersParser.parse(readFixture("ndss-accepted.html"), yearUrl);

        assertThat(papers).extracting(CollectedPaper::externalId).containsExactly("imaginary-paper-one", "imaginary-paper-two");
        CollectedPaper paper = papers.getFirst();
        assertThat(paper.title()).isEqualTo("Imaginary Paper One");
        assertThat(paper.authorNames()).containsExactly("Kim Fake", "Lee Sample");
        assertThat(paper.landingUrl()).isEqualTo("https://www.ndss-symposium.org/ndss-paper/imaginary-paper-one/");
        assertThat(paper.venueName()).isEqualTo("NDSS 2026");
        assertThat(paper.abstractText()).isNull();
    }

    @Test
    void extractsNdssAbstractWithoutAuthorParagraph() {
        String abstractText = NdssPaperPageParser.parseAbstractText(readFixture("ndss-paper-page.html"),
                "https://www.ndss-symposium.org/ndss-paper/imaginary-paper-one/");

        assertThat(abstractText).isEqualTo("가상의 공격 기법을 다룬 시험용 초록 첫 줄. Second invented line about a pretend defense.");
    }
}
