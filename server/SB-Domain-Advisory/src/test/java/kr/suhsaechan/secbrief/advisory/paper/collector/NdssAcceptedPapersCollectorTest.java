package kr.suhsaechan.secbrief.advisory.paper.collector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.createPaperSource;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.createRequest;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.constant.PaperAbstractUse;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * NDSS 수집기: 새 논문만 논문 페이지 읽기, 상한, 논문 페이지 실패는 초록 없이
 */
class NdssAcceptedPapersCollectorTest {

    private static final Instant NOW = Instant.parse("2026-11-30T03:00:00Z");
    private static final String LIST_2026_URL = "https://www.ndss-symposium.org/ndss2026/accepted-papers/";
    private static final String LIST_2027_URL = "https://www.ndss-symposium.org/ndss2027/accepted-papers/";
    private static final String PAPER_ONE_URL = "https://www.ndss-symposium.org/ndss-paper/imaginary-paper-one/";
    private static final String PAPER_TWO_URL = "https://www.ndss-symposium.org/ndss-paper/imaginary-paper-two/";

    private final FeedHttpClient feedHttpClient = mock(FeedHttpClient.class);
    private final Source source = createPaperSource(FeedFormat.NDSS_ACCEPTED,
            "https://www.ndss-symposium.org/ndss{yyyy}/accepted-papers/");

    // 논문 페이지를 여는 경우는 초록 요약 출처일 때만
    @BeforeEach
    void allowAbstract() {
        source.changePaperAbstractUse(PaperAbstractUse.SUMMARIZE);
    }

    @Test
    void returnsAllNewPapersWithoutPaperPagesForTitleLinkOnlySource() {
        givenListPages();
        source.changePaperAbstractUse(PaperAbstractUse.TITLE_LINK_ONLY);

        List<CollectedPaper> papers = new NdssAcceptedPapersCollector(feedHttpClient, 1, Duration.ZERO)
                .collect(createRequest(source, null, NOW, Set.of())).papers();

        assertThat(papers).extracting(CollectedPaper::externalId)
                .containsExactly("imaginary-paper-one", "imaginary-paper-two");
        assertThat(papers).allSatisfy(paper -> assertThat(paper.abstractText()).isNull());
        verify(feedHttpClient, never()).fetch(startsWith("https://www.ndss-symposium.org/ndss-paper/"));
    }

    @Test
    void fetchesPaperPagesOnlyForUnknownIds() {
        givenListPages();
        when(feedHttpClient.fetch(PAPER_TWO_URL)).thenReturn(readFixture("ndss-paper-page.html"));

        List<CollectedPaper> papers = new NdssAcceptedPapersCollector(feedHttpClient, 40, Duration.ZERO)
                .collect(createRequest(source, null, NOW, Set.of("imaginary-paper-one"))).papers();

        assertThat(papers).extracting(CollectedPaper::externalId).containsExactly("imaginary-paper-two");
        assertThat(papers.getFirst().abstractText()).startsWith("가상의 공격 기법을 다룬 시험용 초록");
        verify(feedHttpClient, never()).fetch(PAPER_ONE_URL);
    }

    @Test
    void capsPaperPagesPerRunAndLeavesTheRestForNextRun() {
        givenListPages();
        when(feedHttpClient.fetch(PAPER_ONE_URL)).thenReturn(readFixture("ndss-paper-page.html"));

        List<CollectedPaper> papers = new NdssAcceptedPapersCollector(feedHttpClient, 1, Duration.ZERO)
                .collect(createRequest(source, null, NOW, Set.of())).papers();

        assertThat(papers).extracting(CollectedPaper::externalId).containsExactly("imaginary-paper-one");
        verify(feedHttpClient, times(1)).fetch(startsWith("https://www.ndss-symposium.org/ndss-paper/"));
    }

    @Test
    void returnsPaperWithoutAbstractWhenPaperPageFails() {
        givenListPages();
        when(feedHttpClient.fetch(PAPER_ONE_URL)).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=500"));
        when(feedHttpClient.fetch(PAPER_TWO_URL)).thenReturn("<html></html>".getBytes(UTF_8));

        List<CollectedPaper> papers = new NdssAcceptedPapersCollector(feedHttpClient, 40, Duration.ZERO)
                .collect(createRequest(source, null, NOW, Set.of())).papers();

        assertThat(papers).hasSize(2);
        assertThat(papers).allSatisfy(paper -> assertThat(paper.abstractText()).isNull());
    }

    @Test
    void defaultCapIsForty() {
        assertThat(NdssAcceptedPapersCollector.DEFAULT_MAXIMUM_PAPER_PAGE_COUNT).isEqualTo(40);
    }

    private void givenListPages() {
        when(feedHttpClient.fetch(LIST_2026_URL)).thenReturn(readFixture("ndss-accepted.html"));
        when(feedHttpClient.fetch(LIST_2027_URL)).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=404"));
    }
}
