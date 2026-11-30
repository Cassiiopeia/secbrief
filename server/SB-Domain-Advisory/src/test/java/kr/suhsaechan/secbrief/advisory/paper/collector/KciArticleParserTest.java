package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * KCI 파싱: 전체 건수, 한글 우선 제목·초록, 링크 대체, 등록일(서울), 오류 응답 > "kci error=코드"
 */
class KciArticleParserTest {

    @Test
    void mapsRowsAndPrefersKoreanTitleAndAbstract() {
        KciArticlePage page = KciArticleParser.parse(readFixture("kci-articles.xml"));

        assertThat(page.totalCount()).isEqualTo(250);
        assertThat(page.papers()).extracting(CollectedPaper::externalId).containsExactly("ART009990001", "ART009990002");
        CollectedPaper paper = page.papers().getFirst();
        assertThat(paper.title()).isEqualTo("가상의 침입 탐지 시험 논문");
        assertThat(paper.abstractText()).isEqualTo("시험용으로 지어낸 초록 이에요.");
        assertThat(paper.doi()).isEqualTo("10.9999/kci.invented.1");
        assertThat(paper.landingUrl()).startsWith("https://www.kci.go.kr/kciportal/landing/");
        assertThat(paper.publishedAt()).isEqualTo(Instant.parse("2026-11-25T00:30:00Z"));
        assertThat(paper.venueName()).isEqualTo(KciArticleParser.VENUE_NAME);
        assertThat(paper.isAbstractRetained()).isFalse();
    }

    @Test
    void fallsBackToEnglishTitleAndKciViewUrl() {
        CollectedPaper paper = KciArticleParser.parse(readFixture("kci-articles.xml")).papers().get(1);

        assertThat(paper.title()).isEqualTo("English Only Imaginary Title");
        assertThat(paper.abstractText()).isEqualTo("Only English made-up abstract.");
        assertThat(paper.landingUrl()).endsWith("sereArticleSearchBean.artiId=ART009990002");
        assertThat(paper.doi()).isNull();
    }

    @Test
    void throwsReasonCodeForErrorEnvelope() {
        assertThatThrownBy(() -> KciArticleParser.parse(readFixture("kci-error.xml")))
                .isInstanceOfSatisfying(CustomException.class, exception -> {
                    assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.EXTERNAL_API_ERROR);
                    assertThat(exception.getDetail()).isEqualTo("kci error=30");
                });
    }
}
