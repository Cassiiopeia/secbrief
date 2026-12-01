package kr.suhsaechan.secbrief.advisory.paper.collector;

import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.collector.RequestIntervalThrottle;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * 초록 다시 받기 (#221): arXiv 제목 완전 일치만, NDSS 논문 페이지, Crossref abstract > arXiv 대신, 요청 간격
 * 고정 응답은 모두 직접 지은 문구
 */
class PaperAbstractFetchersTest {

    private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
    private static final Duration ARXIV_REQUEST_INTERVAL = Duration.ofMillis(3100);
    private static final String INVENTED_TITLE = "Pretend Cache-Leaks in Imaginary Processors";
    private static final String NDSS_PAPER_URL = "https://www.ndss-symposium.org/ndss-paper/imaginary-paper-one/";

    private final FeedHttpClient feedHttpClient = mock(FeedHttpClient.class);
    private final List<Duration> sleptDurations = new ArrayList<>();

    @Test
    void arxivFinderUsesOnlyEntryWithSameNormalizedTitle() {
        when(feedHttpClient.fetch(startsWith(ArxivTitleAbstractFinder.API_QUERY_URL))).thenReturn(readFixture("arxiv-api-search.xml"));

        Optional<String> abstractText = createArxivFinder().findAbstractTextByExactTitle(INVENTED_TITLE);

        // 대소문자·하이픈·줄바꿈 차이는 같은 제목, 뒤에 낱말이 더 붙은 제목은 다른 논문
        assertThat(abstractText).contains("We describe an invented side channel on a fictional processor. "
                + "The made-up attack leaks toy secrets in a pretend lab and the fictional fix closes it.");
    }

    @Test
    void arxivFinderReturnsEmptyWhenNoExactTitle() {
        when(feedHttpClient.fetch(startsWith(ArxivTitleAbstractFinder.API_QUERY_URL))).thenReturn(readFixture("arxiv-api-search.xml"));

        assertThat(createArxivFinder().findAbstractTextByExactTitle("Pretend Cache Leaks")).isEmpty();
    }

    @Test
    void arxivFinderBuildsTitlePhraseQueryAndWaitsInterval() {
        when(feedHttpClient.fetch(anyString())).thenReturn(readFixture("arxiv-api-search.xml"));
        ArxivTitleAbstractFinder finder = createArxivFinder();

        finder.findAbstractTextByExactTitle("NetPanic: The Attack Surface You Can’t Syscall");
        finder.findAbstractTextByExactTitle(INVENTED_TITLE);

        // 문장부호는 빼고 낱말만 구 검색, 두 번째 요청은 3.1초 간격만큼 기다림
        assertThat(ArxivTitleAbstractFinder.toTitlePhraseQuery("NetPanic: The Attack Surface You Can’t Syscall"))
                .isEqualTo("ti:\"NetPanic The Attack Surface You Can t Syscall\"");
        verify(feedHttpClient).fetch("https://export.arxiv.org/api/query?search_query="
                + "ti%3A%22NetPanic+The+Attack+Surface+You+Can+t+Syscall%22&start=0&max_results=5");
        assertThat(sleptDurations).containsExactly(ARXIV_REQUEST_INTERVAL);
        assertThat(ArxivTitleAbstractFinder.toTitlePhraseQuery(" : ")).isNull();
    }

    @Test
    void ndssFetcherReadsAbstractFromPaperPage() {
        when(feedHttpClient.fetch(NDSS_PAPER_URL)).thenReturn(readFixture("ndss-paper-page.html"));

        Optional<String> abstractText = new NdssPaperAbstractFetcher(feedHttpClient)
                .fetchAbstractText(new PaperAbstractFetchTarget("Imaginary Paper One", NDSS_PAPER_URL, null));

        assertThat(abstractText).contains("가상의 공격 기법을 다룬 시험용 초록 첫 줄. Second invented line about a pretend defense.");
    }

    @Test
    void ndssFetcherPropagatesRequestFailure() {
        when(feedHttpClient.fetch(NDSS_PAPER_URL)).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=503"));

        assertThatThrownBy(() -> new NdssPaperAbstractFetcher(feedHttpClient)
                .fetchAbstractText(new PaperAbstractFetchTarget("Imaginary Paper One", NDSS_PAPER_URL, null)))
                .isInstanceOf(CustomException.class);
    }

    @Test
    void ieeeSpFetcherUsesArxivExactTitle() {
        when(feedHttpClient.fetch(startsWith(ArxivTitleAbstractFinder.API_QUERY_URL))).thenReturn(readFixture("arxiv-api-search.xml"));

        Optional<String> abstractText = new IeeeSpPaperAbstractFetcher(createArxivFinder()).fetchAbstractText(
                new PaperAbstractFetchTarget(INVENTED_TITLE, "https://sp2026.ieee-security.org/accepted-papers.html", null));

        assertThat(abstractText).hasValueSatisfying(text -> assertThat(text).startsWith("We describe an invented side channel"));
    }

    @Test
    void crossrefFetcherUsesCrossrefAbstractFirst() {
        when(feedHttpClient.fetch(eq("https://api.crossref.org/works/10.9999/invented.ccs.1"), anyMap()))
                .thenReturn(readFixture("crossref-work.json"));

        Optional<String> abstractText = createCrossrefFetcher().fetchAbstractText(new PaperAbstractFetchTarget(
                INVENTED_TITLE, "https://doi.org/10.9999/invented.ccs.1", "10.9999/invented.ccs.1"));

        // JATS 제목(Abstract) 빼고 문단 사이 공백
        assertThat(abstractText).contains("An invented abstract about a fictional protocol flaw. "
                + "The pretend fix is evaluated on toy traffic.");
        verify(feedHttpClient, never()).fetch(startsWith(ArxivTitleAbstractFinder.API_QUERY_URL));
    }

    @Test
    void crossrefFetcherFallsBackToArxivWhenCrossrefHasNoAbstract() {
        when(feedHttpClient.fetch(eq("https://api.crossref.org/works/10.9999/invented.ccs.2"), anyMap()))
                .thenReturn(readFixture("crossref-work-no-abstract.json"));
        when(feedHttpClient.fetch(startsWith(ArxivTitleAbstractFinder.API_QUERY_URL))).thenReturn(readFixture("arxiv-api-search.xml"));

        Optional<String> abstractText = createCrossrefFetcher().fetchAbstractText(new PaperAbstractFetchTarget(
                INVENTED_TITLE, "https://doi.org/10.9999/invented.ccs.2", "10.9999/invented.ccs.2"));

        assertThat(abstractText).hasValueSatisfying(text -> assertThat(text).startsWith("We describe an invented side channel"));
        verify(feedHttpClient).fetch(eq("https://api.crossref.org/works/10.9999/invented.ccs.2"),
                eq(Map.of("Accept", "application/json")));
    }

    @Test
    void crossrefFetcherSkipsCrossrefWithoutDoi() {
        when(feedHttpClient.fetch(startsWith(ArxivTitleAbstractFinder.API_QUERY_URL))).thenReturn(readFixture("arxiv-api-search.xml"));

        Optional<String> abstractText = createCrossrefFetcher().fetchAbstractText(
                new PaperAbstractFetchTarget("Unknown Invented Title", "https://example.org/paper", null));

        assertThat(abstractText).isEmpty();
        verify(feedHttpClient, never()).fetch(anyString(), anyMap());
    }

    @Test
    void crossrefWorkUrlKeepsDoiSlashAndEncodesTheRest() {
        assertThat(CrossrefWorksUrl.toWorkUrl("10.1145/3830454.3846934"))
                .isEqualTo("https://api.crossref.org/works/10.1145/3830454.3846934");
        assertThat(CrossrefWorksUrl.toWorkUrl("10.9999/a<b>#c")).isEqualTo("https://api.crossref.org/works/10.9999/a%3Cb%3E%23c");
    }

    private ArxivTitleAbstractFinder createArxivFinder() {
        return new ArxivTitleAbstractFinder(feedHttpClient,
                new RequestIntervalThrottle(ARXIV_REQUEST_INTERVAL, Clock.fixed(NOW, ZoneOffset.UTC), sleptDurations::add));
    }

    private CrossrefPaperAbstractFetcher createCrossrefFetcher() {
        CrossrefCollector crossrefCollector = new CrossrefCollector(feedHttpClient,
                new RequestIntervalThrottle(Duration.ofSeconds(2), Clock.fixed(NOW, ZoneOffset.UTC), duration -> { }));
        return new CrossrefPaperAbstractFetcher(crossrefCollector, createArxivFinder());
    }
}
