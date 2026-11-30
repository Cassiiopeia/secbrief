package kr.suhsaechan.secbrief.advisory.paper.collector;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import kr.suhsaechan.secbrief.advisory.collector.FeedHttpClient;
import kr.suhsaechan.secbrief.advisory.constant.FeedFormat;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * IACR ePrint 수집기: OAI-PMH ListRecords (from 날짜) > 다음 쪽 토큰 따라 최대 10쪽
 * from = (since, 없으면 지금 - 7일) - 1일의 UTC 날짜 (경계 날 등록분을 놓치지 않게, 중복은 저장 단계가 거름)
 * OAI from 은 고친 날 기준이라 예전 논문의 개정판도 옴 > 처음 올린 날이 from - 7일보다 이른 논문은 뺌 (신규 논문만)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IacrEprintCollector implements PaperCollector {

    // 한 번 수집에 읽는 최대 쪽 수
    static final int MAXIMUM_PAGE_COUNT = 10;
    // since 가 없을 때 거슬러 읽는 기간
    private static final Duration DEFAULT_LOOKBACK = Duration.ofDays(7);
    private static final Duration FROM_DATE_MARGIN = Duration.ofDays(1);
    // 처음 올린 날이 from 보다 이 기간 넘게 이르면 개정판으로 봄 (공개 대기 지연 여유)
    private static final Duration REVISED_PAPER_CUTOFF = Duration.ofDays(7);

    private final FeedHttpClient feedHttpClient;

    @Override
    public FeedFormat supportedFeedFormat() {
        return FeedFormat.IACR_OAI;
    }

    @Override
    public PaperCollectOutcome collect(PaperCollectRequest request) {
        String feedUrl = request.source().getFeedUrl();
        List<CollectedPaper> papers = new ArrayList<>();
        IacrOaiPage page = IacrOaiParser.parse(feedHttpClient.fetch(toFirstPageUrl(feedUrl, request)));
        papers.addAll(page.papers());
        // 다음 쪽 (최대 쪽 수까지)
        int pageCount = 1;
        while (page.hasNextPage() && pageCount < MAXIMUM_PAGE_COUNT) {
            page = IacrOaiParser.parse(feedHttpClient.fetch(toNextPageUrl(feedUrl, page.resumptionToken())));
            papers.addAll(page.papers());
            pageCount++;
        }
        if (page.hasNextPage()) {
            log.warn("[paper collect] iacr page limit reached : pages={}", pageCount);
        }
        Instant firstPostedCutoff = toFromInstant(request).minus(REVISED_PAPER_CUTOFF);
        List<CollectedPaper> newPapers = papers.stream()
                .filter(paper -> paper.publishedAt() == null || !paper.publishedAt().isBefore(firstPostedCutoff))
                .toList();
        log.debug("[paper collect] iacr revised papers skipped : count={}", papers.size() - newPapers.size());
        return PaperCollectOutcome.ofPapers(newPapers);
    }

    // {feedUrl}?verb=ListRecords&metadataPrefix=oai_dc&from=2026-11-22
    static String toFirstPageUrl(String feedUrl, PaperCollectRequest request) {
        String fromDate = toFromInstant(request).atZone(ZoneOffset.UTC).toLocalDate().toString();
        return feedUrl + "?verb=ListRecords&metadataPrefix=oai_dc&from=" + fromDate;
    }

    // (since, 없으면 지금 - 7일) - 1일
    private static Instant toFromInstant(PaperCollectRequest request) {
        Instant since = request.since() != null ? request.since() : request.now().minus(DEFAULT_LOOKBACK);
        return since.minus(FROM_DATE_MARGIN);
    }

    private static String toNextPageUrl(String feedUrl, String resumptionToken) {
        return feedUrl + "?verb=ListRecords&resumptionToken="
                + URLEncoder.encode(resumptionToken, StandardCharsets.UTF_8);
    }
}
