package kr.suhsaechan.secbrief.advisory.paper.collector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import org.junit.jupiter.api.Test;

/**
 * IACR OAI 파싱: 필드 매핑, 삭제 기록 버림, 가장 이른 날짜, 다음 쪽 토큰, 결과 없음·오류 응답, XXE 거부
 */
class IacrOaiParserTest {

    @Test
    void mapsRecordAndSkipsDeleted() {
        IacrOaiPage page = IacrOaiParser.parse(readFixture("iacr-oai-page1.xml"));

        assertThat(page.papers()).hasSize(1);
        CollectedPaper paper = page.papers().getFirst();
        assertThat(paper.externalId()).isEqualTo("2026/9001");
        assertThat(paper.title()).isEqualTo("An Invented \"Toy\" Signature Scheme");
        assertThat(paper.landingUrl()).isEqualTo("https://eprint.iacr.org/2026/9001");
        assertThat(paper.authorNames()).containsExactly("Erin Madeup", "Frank Notreal");
        assertThat(paper.subjectHints()).containsExactly("Public-key cryptography");
        assertThat(paper.abstractText()).isEqualTo("We describe a toy scheme with parameter $n<2^k$ for testing only.");
        assertThat(paper.publishedAt()).isEqualTo(Instant.parse("2026-11-28T01:02:03Z"));
        assertThat(paper.contentLicenseUrl()).isEqualTo("https://creativecommons.org/licenses/by/4.0/");
        assertThat(paper.venueName()).isEqualTo(IacrOaiParser.VENUE_NAME);
        assertThat(paper.isAbstractRetained()).isTrue();
        assertThat(paper.isPreprint()).isTrue();
        assertThat(page.resumptionToken()).isEqualTo("token/with+chars");
    }

    @Test
    void treatsEmptyTokenAsLastPageAndReadsDateOnlyValue() {
        IacrOaiPage page = IacrOaiParser.parse(readFixture("iacr-oai-page2.xml"));

        assertThat(page.hasNextPage()).isFalse();
        assertThat(page.papers().getFirst().publishedAt()).isEqualTo(Instant.parse("2026-11-27T00:00:00Z"));
    }

    @Test
    void returnsEmptyPageForNoRecordsMatch() {
        String body = "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><error code=\"noRecordsMatch\"/></OAI-PMH>";

        IacrOaiPage page = IacrOaiParser.parse(body.getBytes(UTF_8));

        assertThat(page.papers()).isEmpty();
        assertThat(page.hasNextPage()).isFalse();
    }

    @Test
    void throwsForOtherOaiErrors() {
        String body = "<OAI-PMH xmlns=\"http://www.openarchives.org/OAI/2.0/\"><error code=\"badResumptionToken\"/></OAI-PMH>";

        assertThatThrownBy(() -> IacrOaiParser.parse(body.getBytes(UTF_8)))
                .isInstanceOf(CustomException.class)
                .hasMessageContaining("oai error=badResumptionToken");
    }

    @Test
    void rejectsDoctype() {
        String body = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]><OAI-PMH>&e;</OAI-PMH>";

        assertThatThrownBy(() -> IacrOaiParser.parse(body.getBytes(UTF_8))).isInstanceOf(CustomException.class);
    }
}
