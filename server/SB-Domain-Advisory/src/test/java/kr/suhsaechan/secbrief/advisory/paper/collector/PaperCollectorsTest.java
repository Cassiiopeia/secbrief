package kr.suhsaechan.secbrief.advisory.paper.collector;

import static java.nio.charset.StandardCharsets.UTF_8;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.createPaperSource;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.createRequest;
import static kr.suhsaechan.secbrief.advisory.paper.collector.PaperFixtures.readFixture;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import kr.suhsaechan.secbrief.advisory.collector.FeedFetchResult;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.collector.FeedValidators;
import kr.suhsaechan.secbrief.advisory.collector.RequestIntervalThrottle;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import kr.suhsaechan.secbrief.advisory.entity.Source;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * 논문 수집기 (HTTP 가짜): arXiv 304, ePrint 쪽 넘김, Crossref 주소·멈춤·요청 간격, 학회 404 연도 건너뜀·전부 실패
 */
class PaperCollectorsTest {

    private static final Instant NOW = Instant.parse("2026-11-30T03:00:00Z");
    private static final Duration CROSSREF_REQUEST_INTERVAL = Duration.ofSeconds(2);

    private final FeedHttpClient feedHttpClient = mock(FeedHttpClient.class);

    @Test
    void arxivReturnsNotModifiedOn304() {
        Source source = createPaperSource(FeedFormat.ARXIV_RSS, "https://rss.arxiv.org/rss/cs.CR");
        source.replaceFeedValidators("\"old\"", null);
        FeedValidators storedValidators = new FeedValidators("\"old\"", null);
        when(feedHttpClient.fetchIfChanged(source.getFeedUrl(), storedValidators))
                .thenReturn(FeedFetchResult.notModified(storedValidators));

        PaperCollectOutcome outcome = new ArxivRssCollector(feedHttpClient).collect(createRequest(source, null, NOW, Set.of()));

        assertThat(outcome.isNotModified()).isTrue();
        assertThat(outcome.papers()).isEmpty();
    }

    @Test
    void eprintFollowsResumptionTokenWithEncodedValue() {
        Source source = createPaperSource(FeedFormat.IACR_OAI, "https://eprint.iacr.org/oai");
        when(feedHttpClient.fetch("https://eprint.iacr.org/oai?verb=ListRecords&metadataPrefix=oai_dc&from=2026-11-24"))
                .thenReturn(readFixture("iacr-oai-page1.xml"));
        when(feedHttpClient.fetch("https://eprint.iacr.org/oai?verb=ListRecords&resumptionToken=token%2Fwith%2Bchars"))
                .thenReturn(readFixture("iacr-oai-page2.xml"));

        PaperCollectOutcome outcome = new IacrEprintCollector(feedHttpClient)
                .collect(createRequest(source, Instant.parse("2026-11-25T10:00:00Z"), NOW, Set.of()));

        // 2025/0100: 이번 주에 고친 예전 논문 > 뺌
        assertThat(outcome.papers()).extracting(CollectedPaper::externalId).containsExactly("2026/9001", "2026/9003");
    }

    @Test
    void eprintDefaultsToSevenDaysBeforeNowMinusOneDay() {
        Source source = createPaperSource(FeedFormat.IACR_OAI, "https://eprint.iacr.org/oai");

        assertThat(IacrEprintCollector.toFirstPageUrl(source.getFeedUrl(), createRequest(source, null, NOW, Set.of())))
                .endsWith("from=2026-11-22");
    }

    @Test
    void crossrefAppendsDateFilterAndPagingToFeedUrl() {
        String feedUrl = "https://api.crossref.org/works?query.container-title=ACM+SIGSAC&filter=type:proceedings-article&rows=5";

        assertThat(CrossrefWorksUrl.toPageUrl(feedUrl, "2026-11-20", 200))
                .isEqualTo("https://api.crossref.org/works?query.container-title=ACM+SIGSAC"
                        + "&filter=type:proceedings-article,from-created-date:2026-11-20&rows=100"
                        + "&select=DOI,title,author,container-title,published,created,abstract,license,URL,type&offset=200");
        assertThat(CrossrefWorksUrl.toPageUrl("https://api.crossref.org/works?query=x", "2026-11-20", 0))
                .contains("query=x&filter=from-created-date:2026-11-20&rows=100");
        assertThat(CrossrefWorksUrl.findContainerTitleQuery(feedUrl)).isEqualTo("ACM SIGSAC");
    }

    @Test
    void crossrefStopsWhenPageHasFewerItemsThanPageSize() {
        Source source = createPaperSource(FeedFormat.CROSSREF_API,
                "https://api.crossref.org/works?query.container-title=ACM+SIGSAC+Conference+on+Computer+and+Communications+Security");
        when(feedHttpClient.fetch(anyString(), anyMap())).thenReturn(readFixture("crossref-works.json"));

        PaperCollectOutcome outcome = new CrossrefCollector(feedHttpClient, createCrossrefThrottle(new ArrayList<>()))
                .collect(createRequest(source, Instant.parse("2026-11-10T00:00:00Z"), NOW, Set.of()));

        assertThat(outcome.papers()).extracting(CollectedPaper::externalId).containsExactly("10.9999/invented.1");
        verify(feedHttpClient, times(1)).fetch(startsWith("https://api.crossref.org/works?query.container-title="), anyMap());
        verify(feedHttpClient).fetch(contains("from-created-date:2026-11-08"),
                eq(Map.of("Accept", "application/json")));
    }

    // #205: Crossref 출처 2곳이 이어서 수집될 때 두 번째 요청이 간격만큼 기다림 (연속 요청 429 방지)
    @Test
    void crossrefWaitsRequestIntervalAcrossSources() {
        Source securityJournals = createPaperSource(FeedFormat.CROSSREF_API,
                "https://api.crossref.org/works?filter=issn:1556-6013");
        Source acmCcs = createPaperSource(FeedFormat.CROSSREF_API,
                "https://api.crossref.org/works?query.container-title=ACM+SIGSAC+Conference+on+Computer+and+Communications+Security");
        when(feedHttpClient.fetch(anyString(), anyMap())).thenReturn(readFixture("crossref-works.json"));
        List<Duration> sleptDurations = new ArrayList<>();
        CrossrefCollector collector = new CrossrefCollector(feedHttpClient, createCrossrefThrottle(sleptDurations));

        collector.collect(createRequest(securityJournals, null, NOW, Set.of()));
        collector.collect(createRequest(acmCcs, null, NOW, Set.of()));

        assertThat(sleptDurations).containsExactly(CROSSREF_REQUEST_INTERVAL);
        verify(feedHttpClient, times(2)).fetch(anyString(), anyMap());
    }

    // 시계를 멈춰 둔 간격 조절기 (대기 시간만 기록)
    private static RequestIntervalThrottle createCrossrefThrottle(List<Duration> sleptDurations) {
        return new RequestIntervalThrottle(CROSSREF_REQUEST_INTERVAL, Clock.fixed(NOW, ZoneOffset.UTC), sleptDurations::add);
    }

    @Test
    void conferenceSkipsNotFoundYear() {
        Source source = createPaperSource(FeedFormat.USENIX_SESSIONS,
                "https://www.usenix.org/conference/usenixsecurity{yy}/technical-sessions");
        when(feedHttpClient.fetch("https://www.usenix.org/conference/usenixsecurity26/technical-sessions"))
                .thenReturn(readFixture("usenix-sessions.html"));
        when(feedHttpClient.fetch("https://www.usenix.org/conference/usenixsecurity27/technical-sessions"))
                .thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=404"));

        PaperCollectOutcome outcome = new UsenixSessionsCollector(feedHttpClient)
                .collect(createRequest(source, null, NOW, Set.of()));

        // 같은 발표 2번 > 1건
        assertThat(outcome.papers()).extracting(CollectedPaper::externalId).containsExactly("usenixsecurity26/example-alice");
    }

    @Test
    void conferenceRethrowsWhenEveryYearFailsWithNonNotFound() {
        Source source = createPaperSource(FeedFormat.IEEE_SP_ACCEPTED, "https://sp{yyyy}.ieee-security.org/accepted-papers.html");
        when(feedHttpClient.fetch(anyString())).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=503"));

        assertThatThrownBy(() -> new IeeeSpAcceptedPapersCollector(feedHttpClient)
                .collect(createRequest(source, null, NOW, Set.of())))
                .isInstanceOf(CustomException.class)
                .hasMessageContaining("status=503");
    }

    @Test
    void conferenceReturnsEmptyWhenEveryYearIsNotFound() {
        Source source = createPaperSource(FeedFormat.IEEE_SP_ACCEPTED, "https://sp{yyyy}.ieee-security.org/accepted-papers.html");
        when(feedHttpClient.fetch(anyString())).thenThrow(new CustomException(ErrorCode.EXTERNAL_API_ERROR, "status=404"));

        assertThat(new IeeeSpAcceptedPapersCollector(feedHttpClient)
                .collect(createRequest(source, null, NOW, Set.of())).papers()).isEmpty();
    }

    @Test
    void ieeeSpParsesAvailableYear() {
        Source source = createPaperSource(FeedFormat.IEEE_SP_ACCEPTED, "https://sp{yyyy}.ieee-security.org/accepted-papers.html");
        when(feedHttpClient.fetch("https://sp2026.ieee-security.org/accepted-papers.html"))
                .thenReturn(readFixture("ieee-sp-accepted.html"));
        when(feedHttpClient.fetch("https://sp2027.ieee-security.org/accepted-papers.html"))
                .thenReturn("<html></html>".getBytes(UTF_8));

        assertThat(new IeeeSpAcceptedPapersCollector(feedHttpClient)
                .collect(createRequest(source, null, NOW, Set.of())).papers()).hasSize(1);
        verify(feedHttpClient, never()).fetch(anyString(), anyMap());
    }
}
