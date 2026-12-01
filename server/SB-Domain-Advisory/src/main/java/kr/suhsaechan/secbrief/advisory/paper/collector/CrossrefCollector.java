package kr.suhsaechan.secbrief.advisory.paper.collector;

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
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Crossref 수집기 (ACM CCS, IEEE TIFS·TDSC 등): 등록일 거름 + 관련도 순 쪽 넘김 최대 5쪽 > 학회 이름 낱말 거름
 * 등록일 기준 = (since, 없으면 지금 - 30일) - 2일, 거른 뒤 남은 글이 없는 쪽에서 멈춤
 */
@Component
public class CrossrefCollector implements PaperCollector {

    // 한 번 수집에 읽는 최대 쪽 수
    static final int MAXIMUM_PAGE_COUNT = 5;
    private static final Duration DEFAULT_LOOKBACK = Duration.ofDays(30);
    // 등록 처리 지연 여유
    private static final Duration FROM_DATE_MARGIN = Duration.ofDays(2);
    private static final Map<String, String> JSON_ACCEPT_HEADER = Map.of("Accept", "application/json");

    private final FeedHttpClient feedHttpClient;
    // 공개 풀 한도 1초에 1회 > 요청 사이 간격, Crossref 출처 전체가 공유 (연속 요청 시 429, #205)
    private final RequestIntervalThrottle requestThrottle;

    @Autowired
    public CrossrefCollector(FeedHttpClient feedHttpClient, Clock clock,
            @Value("${secbrief.paper.crossref-request-interval-milliseconds}") long requestIntervalMilliseconds) {
        this(feedHttpClient, new RequestIntervalThrottle(Duration.ofMillis(requestIntervalMilliseconds), clock, Thread::sleep));
    }

    // 대기 기록용 간격 조절기를 넣는 테스트용
    CrossrefCollector(FeedHttpClient feedHttpClient, RequestIntervalThrottle requestThrottle) {
        this.feedHttpClient = feedHttpClient;
        this.requestThrottle = requestThrottle;
    }

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.CROSSREF_API;
    }

    @Override
    public PaperCollectOutcome collect(PaperCollectRequest request) {
        String feedUrl = request.source().getFeedUrl();
        String fromCreatedDate = toFromCreatedDate(request);
        List<String> requiredVenueWords = CrossrefWorksParser.toRequiredVenueWords(
                CrossrefWorksUrl.findContainerTitleQuery(feedUrl));
        List<CollectedPaper> papers = new ArrayList<>();
        // 쪽 넘김 (마지막 쪽·남은 글 없는 쪽·최대 쪽 수에서 멈춤)
        for (int pageCount = 0; pageCount < MAXIMUM_PAGE_COUNT; pageCount++) {
            requestThrottle.awaitTurn();
            byte[] responseBody = feedHttpClient.fetch(CrossrefWorksUrl.toPageUrl(feedUrl, fromCreatedDate,
                    pageCount * CrossrefWorksUrl.ROWS_PER_PAGE), JSON_ACCEPT_HEADER);
            CrossrefWorksPage page = CrossrefWorksParser.parse(responseBody, requiredVenueWords);
            papers.addAll(page.papers());
            if (page.papers().isEmpty() || page.receivedItemCount() < CrossrefWorksUrl.ROWS_PER_PAGE) {
                break;
            }
        }
        return PaperCollectOutcome.ofPapers(papers);
    }

    /** DOI 1건의 Crossref 초록 (없으면 empty, 수집과 같은 요청 간격 공유, #221) */
    public Optional<String> fetchWorkAbstractText(String doi) {
        requestThrottle.awaitTurn();
        return Optional.ofNullable(CrossrefWorksParser.parseWorkAbstractText(
                feedHttpClient.fetch(CrossrefWorksUrl.toWorkUrl(doi), JSON_ACCEPT_HEADER)));
    }

    private static String toFromCreatedDate(PaperCollectRequest request) {
        Instant since = request.since() != null ? request.since() : request.now().minus(DEFAULT_LOOKBACK);
        return since.minus(FROM_DATE_MARGIN).atZone(ZoneOffset.UTC).toLocalDate().toString();
    }
}
